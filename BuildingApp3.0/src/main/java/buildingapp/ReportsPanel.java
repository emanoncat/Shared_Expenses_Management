package buildingapp;

import java.awt.*;
import java.io.*;
import java.math.BigDecimal;
import java.nio.file.*;
import java.util.List;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import javax.swing.filechooser.FileNameExtensionFilter;

public final class ReportsPanel extends JPanel implements Ui.Refreshable {
    static final String[] TITLES = {"Apartment balances","Monthly expenses","Apartment statement","Expense collections"};
    static final String[] NOTES = {"Assigned charges only, including apartments with no balance.",
            "Grouped by expense month. Collected includes later payments toward those bills.",
            "Current charges and cumulative payments for the selected apartment.",
            "Remaining includes costs that have not yet been assigned to apartments."};
    static final String[][] COLUMNS = {
        {"Apartment","Due","Paid","Remaining"},
        {"Month","Expenses","Collected","Remaining"},
        {"Expense","Date","Due","Paid","Remaining"},
        {"Expense","Date","Total","Assigned","Collected","Remaining"}};
    static final String[] SQL = {
        """
        SELECT a.apartment_number, coalesce(sum(p.amount_due),0), coalesce(sum(p.amount_paid),0),
               coalesce(sum(p.amount_due-p.amount_paid),0)
        FROM apartment a LEFT JOIN payment p USING(apartment_id)
        GROUP BY a.apartment_id ORDER BY a.apartment_number
        """,
        """
        SELECT to_char(e.expense_date,'YYYY-MM'), sum(e.total_amount), sum(coalesce(p.paid,0)),
               sum(e.total_amount-coalesce(p.paid,0))
        FROM shared_expense e LEFT JOIN
             (SELECT expense_id,sum(amount_paid) paid FROM payment GROUP BY expense_id) p USING(expense_id)
        GROUP BY 1 ORDER BY 1
        """,
        """
        SELECT e.expense_name,e.expense_date,p.amount_due,p.amount_paid,p.amount_due-p.amount_paid
        FROM payment p JOIN shared_expense e USING(expense_id)
        WHERE p.apartment_id=? ORDER BY e.expense_date DESC,e.expense_id
        """,
        """
        SELECT e.expense_name,e.expense_date,e.total_amount,coalesce(sum(p.amount_due),0),
               coalesce(sum(p.amount_paid),0),e.total_amount-coalesce(sum(p.amount_paid),0)
        FROM shared_expense e LEFT JOIN payment p USING(expense_id)
        GROUP BY e.expense_id ORDER BY e.expense_date DESC,e.expense_id
        """};

    record Data(int kind,String title,List<Object[]> rows,BigDecimal total,BigDecimal paid,int[] counts) {
        String[] labels() {
            return new String[]{kind==0 || kind==2 ? "Assigned" : "Expenses","Collected","Remaining"};
        }
        BigDecimal[] amounts() {return new BigDecimal[]{total,paid,total.subtract(paid)};}
    }

    static Data load(int kind,Item apt) throws Exception {
        boolean one = kind==2;
        String title = TITLES[kind] + (one && apt!=null ? " · "+apt.label : "");
        List<Object[]> rows = one ? apt==null ? List.of() : Dao.query(SQL[kind],apt.id) : Dao.query(SQL[kind]);
        BigDecimal total=BigDecimal.ZERO,paid=BigDecimal.ZERO;
        for(Object[] row:rows) {
            total=total.add((BigDecimal)row[kind>=2?2:1]);
            paid=paid.add((BigDecimal)row[row.length-2]);
        }
        String statuses="SELECT count(*) FILTER(WHERE payment_status='Paid'), count(*) FILTER(WHERE payment_status='Partial'), "
                +"count(*) FILTER(WHERE payment_status='Unpaid') FROM payment";
        int[] counts=new int[3];
        if (!one || apt!=null) {
            Object[] r=(one?Dao.query(statuses+" WHERE apartment_id=?",apt.id):Dao.query(statuses)).get(0);
            for(int i=0;i<3;i++) counts[i]=((Number)r[i]).intValue();
        }
        return new Data(kind,title,rows,total,paid,counts);
    }

    private final JComboBox<String> kind=new JComboBox<>(TITLES);
    private final JComboBox<Item> apartment=new JComboBox<>();
    private final JButton pdf=Ui.primary("Export PDF");
    private final JPanel detail=new JPanel(new BorderLayout());
    private final JLabel note=Ui.muted("");
    private Data data;
    private boolean loading;

    public ReportsPanel() {
        super(new BorderLayout(0,12));
        setBackground(Theme.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(22,26,24,26));
        JLabel title=new JLabel("Reports");
        title.setFont(Theme.title(24));
        JPanel head=new JPanel(new BorderLayout(0,6));
        head.setOpaque(false);
        head.add(title,BorderLayout.WEST);
        JPanel actions=new JPanel(new FlowLayout(FlowLayout.RIGHT,7,0));
        actions.setOpaque(false);
        JButton refresh=Ui.plain("Refresh");
        actions.add(kind);actions.add(apartment);actions.add(refresh);actions.add(pdf);
        head.add(actions,BorderLayout.EAST);
        head.add(note,BorderLayout.SOUTH);
        add(head,BorderLayout.NORTH);
        JPanel body=new JPanel(new BorderLayout(0,12));
        body.setOpaque(false);
        Ui.Card chart=new Ui.Card(){
            protected void paintComponent(Graphics g){
                super.paintComponent(g);
                if(data!=null) {
                    Graphics2D ctx=Ui.smooth(g);
                    drawCharts(ctx,data,getWidth(),getHeight());
                    ctx.dispose();
                }
            }
        };
        chart.setPreferredSize(new Dimension(500,250));
        body.add(chart,BorderLayout.NORTH);
        detail.setOpaque(false);
        body.add(detail);
        add(body);
        apartment.setVisible(false);
        kind.addActionListener(e->refresh());
        apartment.addActionListener(e->{if(!loading) reload();});
        refresh.addActionListener(e->refresh());
        pdf.setToolTipText("Generate this report with JasperReports");
        pdf.addActionListener(e->export());
    }

    public void refresh() {
        loading=true;
        try {
            apartment.setVisible(kind.getSelectedIndex()==2);
            Ui.run(this,()->{
                Ui.setItems(apartment,Dao.apartmentItems());
                reload();
            });
        } finally {loading=false;}
    }

    private void reload() {
        data=null;
        detail.removeAll();
        pdf.setEnabled(false);
        Ui.run(this,()->{
            int k=kind.getSelectedIndex();
            data=load(k,(Item)apartment.getSelectedItem());
            note.setText(NOTES[k]);
            String[] cols=COLUMNS[k];
            DefaultTableModel model=Ui.model(cols);
            for(Object[] row:data.rows()) model.addRow(row);
            JTable table=new JTable(model);
            table.setRowHeight(34);
            table.setFillsViewportHeight(true);
            table.setShowGrid(false);
            table.setAutoCreateRowSorter(true);
            table.setSelectionBackground(Theme.ACCENT_SOFT);
            table.setDefaultRenderer(BigDecimal.class,new javax.swing.table.DefaultTableCellRenderer(){
                public Component getTableCellRendererComponent(JTable t,Object v,boolean s,boolean f,int r,int c){
                    super.getTableCellRendererComponent(t,Ui.money((BigDecimal)v),s,f,r,c);
                    setHorizontalAlignment(RIGHT);
                    setBorder(BorderFactory.createEmptyBorder(0,0,0,12));
                    return this;
                }
            });
            table.getColumnModel().getColumn(0).setPreferredWidth(200);
            detail.add(data.rows().isEmpty()?new JLabel("No records for this report",JLabel.CENTER):Ui.tableCard(table));
            pdf.setEnabled(!data.rows().isEmpty());
        });
        revalidate();repaint();
    }

    private void export() {
        Data snapshot=data;
        JFileChooser chooser=new JFileChooser();
        chooser.setFileFilter(new FileNameExtensionFilter("PDF document","pdf"));
        chooser.setSelectedFile(new File(TITLES[snapshot.kind()].replace(' ','-')+".pdf"));
        if(chooser.showSaveDialog(this)!=JFileChooser.APPROVE_OPTION)return;
        File selected=chooser.getSelectedFile();
        if(!selected.getName().toLowerCase().endsWith(".pdf"))selected=new File(selected+".pdf");
        Path path=selected.toPath().toAbsolutePath();
        if(Files.exists(path)&&JOptionPane.showConfirmDialog(this,"Replace "+path.getFileName()+"?",
                "Export PDF",JOptionPane.YES_NO_OPTION)!=JOptionPane.YES_OPTION)return;
        pdf.setEnabled(false);
        new SwingWorker<Void,Void>(){
            protected Void doInBackground() throws Exception {JasperReportsExporter.write(snapshot,path);return null;}
            protected void done(){
                pdf.setEnabled(data!=null&&!data.rows().isEmpty());
                try{get();Ui.toast(ReportsPanel.this,"Saved "+path.getFileName());}
                catch(Exception ex){Ui.error(ReportsPanel.this,ex);}
            }
        }.execute();
    }

    static String fit(Graphics2D g,String s,int width){
        if(g.getFontMetrics().stringWidth(s)<=width)return s;
        while(s.length()>0&&g.getFontMetrics().stringWidth(s+"…")>width)s=s.substring(0,s.length()-1);
        return s+"…";
    }

    static void drawCharts(Graphics2D g,Data d,int w,int h) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        for(int i=0;i<3;i++){
            int x=20+i*(w-24)/3;
            g.setColor(Theme.MUTED);g.setFont(Theme.font(13));g.drawString(d.labels()[i],x,23);
            g.setColor(i==2?Theme.DANGER:Theme.TEXT);g.setFont(Theme.bold(20));
            g.drawString(Ui.money(d.amounts()[i]),x,50);
        }
        g.setColor(Theme.LINE);g.drawLine(18,65,w-18,65);
        int edge=w-300;
        g.drawLine(edge,80,edge,h-16);
        g.setFont(Theme.bold(14));g.setColor(Theme.TEXT);
        boolean monthly=d.kind()==1;
        g.drawString(monthly?"Monthly expenses  ·  Latest 5":"Largest remaining balances  ·  Top 5",20,91);
        g.drawString("Payment status",edge+20,91);
        var rows=new java.util.ArrayList<>(d.rows());
        int col=monthly?1:COLUMNS[d.kind()].length-1;
        if(monthly) rows=new java.util.ArrayList<>(rows.subList(Math.max(0,rows.size()-5),rows.size()));
        else rows.sort((a,b)->((BigDecimal)b[col]).compareTo((BigDecimal)a[col]));
        double max=rows.stream().mapToDouble(r->((BigDecimal)r[col]).doubleValue()).max().orElse(0);
        g.setFont(Theme.font(12));
        if(rows.isEmpty())g.drawString("No data",20,125);
        int start=Math.min(180,edge/3);
        for(int i=0;i<Math.min(rows.size(),5);i++){
            Object[] r=rows.get(i);
            int y=116+i*26;
            g.setColor(Theme.TEXT);
            g.drawString(fit(g,(d.kind()==0?"Apt ":"")+r[0],start-32),20,y+4);
            int width=edge-start-138;
            g.setColor(Theme.STRIPE);g.fillRoundRect(start,y-6,width,12,8,8);
            g.setColor(Theme.ACCENT);
            if(max>0)g.fillRoundRect(start,y-6,(int)(width*((BigDecimal)r[col]).doubleValue()/max),12,8,8);
            String amount=Ui.money((BigDecimal)r[col]);
            g.setColor(Theme.TEXT);g.drawString(amount,edge-18-g.getFontMetrics().stringWidth(amount),y+4);
        }
        Color[] colors={Theme.ACCENT,Theme.BRASS,Theme.DANGER};
        String[] labels={"Paid","Partial","Unpaid"};
        int sum=java.util.Arrays.stream(d.counts()).sum(),angle=0;
        int cx=edge+76,cy=165;
        g.setColor(Theme.LINE);g.fillOval(cx-53,cy-53,106,106);
        for(int i=0;i<3;i++){
            g.setColor(colors[i]);
            int arc=sum==0?0:i==2?360-angle:(int)Math.round(360.0*d.counts()[i]/sum);
            g.fillArc(cx-53,cy-53,106,106,90-angle,-arc);angle+=arc;
            g.fillOval(edge+149,132+i*29,9,9);
            g.setColor(Theme.TEXT);g.drawString(labels[i]+"   "+d.counts()[i],edge+168,141+i*29);
        }
        g.setColor(Color.WHITE);g.fillOval(cx-37,cy-37,74,74);
        g.setColor(Theme.TEXT);g.setFont(Theme.bold(17));
        g.drawString(""+sum,cx-g.getFontMetrics().stringWidth(""+sum)/2,cy+6);
    }
}

