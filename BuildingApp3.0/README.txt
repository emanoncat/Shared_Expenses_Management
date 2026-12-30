
Open the BuildingApp folder containing pom.xml in NetBeans with JDK 18 or newer.
Use an existing PostgreSQL database with the apartment, resident, shared_expense and payment tables.
In src/main/java/buildingapp/Db.java, check the host, port, database and username and enter your own PostgreSQL password. The password has been left blank for sharing.
Choose Clean and Build with internet access for the first Maven dependency download.
Run the project with F6. Open Reports to generate PDFs.
Maven regenerates the executable at target/BuildingApp-1.0.jar.
