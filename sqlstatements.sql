CREATE TABLE apartment (
    apartment_id      INT          NOT NULL,
    apartment_number  VARCHAR(10)  NOT NULL,
    floor_number      INT          NOT NULL,
    CONSTRAINT pk_apartment PRIMARY KEY (apartment_id),
    CONSTRAINT uq_apartment_number UNIQUE (apartment_number),
    CONSTRAINT chk_apartment_floor CHECK (floor_number >= 0)
);

CREATE TABLE resident (
    resident_id    INT           NOT NULL,
    resident_name  VARCHAR(100)  NOT NULL,
    phone_number   VARCHAR(20)   NOT NULL,
    apartment_id   INT           NOT NULL,
    CONSTRAINT pk_resident PRIMARY KEY (resident_id)
);

CREATE TABLE shared_expense (
    expense_id    INT             NOT NULL,
    expense_name  VARCHAR(100)    NOT NULL,
    total_amount  NUMERIC(10, 2)  NOT NULL,
    expense_date  DATE            NOT NULL DEFAULT CURRENT_DATE,
    description   VARCHAR(255),
    CONSTRAINT pk_shared_expense PRIMARY KEY (expense_id),
    CONSTRAINT chk_expense_total CHECK (total_amount > 0)
);

CREATE TABLE payment (
    payment_id      INT             NOT NULL,
    apartment_id    INT             NOT NULL,
    expense_id      INT             NOT NULL,
    amount_due      NUMERIC(10, 2)  NOT NULL,
    amount_paid     NUMERIC(10, 2)  NOT NULL DEFAULT 0,
    payment_date    DATE,
    payment_status  VARCHAR(10)     NOT NULL DEFAULT 'Unpaid',
    CONSTRAINT pk_payment PRIMARY KEY (payment_id),
    CONSTRAINT uq_payment_apartment_expense UNIQUE (apartment_id, expense_id),
    CONSTRAINT chk_payment_amount_due CHECK (amount_due > 0),
    CONSTRAINT chk_payment_amount_paid CHECK ((amount_paid >= 0) AND (amount_paid <= amount_due)),
    CONSTRAINT chk_payment_status CHECK (payment_status IN ('Paid', 'Partial', 'Unpaid'))
);

ALTER TABLE resident
    ADD CONSTRAINT fk_resident_apartment FOREIGN KEY (apartment_id)
    REFERENCES apartment (apartment_id)
    ON DELETE CASCADE ON UPDATE CASCADE;

ALTER TABLE payment
    ADD CONSTRAINT fk_payment_apartment FOREIGN KEY (apartment_id)
    REFERENCES apartment (apartment_id)
    ON UPDATE CASCADE;

ALTER TABLE payment
    ADD CONSTRAINT fk_payment_expense FOREIGN KEY (expense_id)
    REFERENCES shared_expense (expense_id)
    ON UPDATE CASCADE;

INSERT INTO apartment (apartment_id, apartment_number, floor_number) VALUES
    (1, '101', 1),
    (2, '102', 1),
    (3, '201', 2),
    (4, '202', 2),
    (5, '301', 3);

INSERT INTO resident (resident_id, resident_name, phone_number, apartment_id) VALUES
    (1, 'Ahmad Hassan',    '012-3456781', 1),
    (2, 'Fatimah Ali',     '012-3456782', 1),
    (3, 'Lim Wei Jie',     '013-2233445', 2),
    (4, 'Siti Aminah',     '014-5566778', 3),
    (5, 'Rajesh Kumar',    '016-7788990', 4),
    (6, 'Priya Rajesh',    '016-7788991', 4),
    (7, 'Omar Khalid',     '017-1122334', 5),
    (8, 'Nur Aisyah Omar', '017-1122335', 5);

INSERT INTO shared_expense (expense_id, expense_name, total_amount, expense_date, description) VALUES
    (1, 'Elevator Cleaning', 500.00,  '2026-09-05', 'Monthly cleaning of the building elevator'),
    (2, 'Electricity',       1250.00, '2026-09-30', 'Electricity bill for the lobby, corridors and elevator'),
    (3, 'Maintenance',       2000.00, '2026-10-12', 'Repair of the main water pump'),
    (4, 'Water',             400.00,  '2026-10-31', 'Shared water bill for the garden and cleaning'),
    (5, 'Security',          1500.00, '2026-11-01', 'Monthly security guard service');

INSERT INTO payment (payment_id, apartment_id, expense_id, amount_due, amount_paid, payment_date, payment_status) VALUES
    (1,  1, 1, 100.00, 100.00, '2026-09-07', 'Paid'),
    (2,  2, 1, 100.00, 100.00, '2026-09-08', 'Paid'),
    (3,  3, 1, 100.00, 100.00, '2026-09-10', 'Paid'),
    (4,  4, 1, 100.00, 100.00, '2026-09-12', 'Paid'),
    (5,  5, 1, 100.00, 100.00, '2026-09-15', 'Paid'),
    (6,  1, 2, 250.00, 250.00, '2026-10-02', 'Paid'),
    (7,  2, 2, 250.00, 250.00, '2026-10-05', 'Paid'),
    (8,  3, 2, 250.00, 150.00, '2026-10-06', 'Partial'),
    (9,  4, 2, 250.00, 250.00, '2026-10-03', 'Paid'),
    (10, 5, 2, 250.00,   0.00, NULL,         'Unpaid'),
    (11, 1, 3, 400.00, 400.00, '2026-10-15', 'Paid'),
    (12, 2, 3, 400.00, 200.00, '2026-10-20', 'Partial'),
    (13, 3, 3, 400.00,   0.00, NULL,         'Unpaid'),
    (14, 4, 3, 400.00, 400.00, '2026-10-14', 'Paid'),
    (15, 5, 3, 400.00, 100.00, '2026-10-25', 'Partial');

