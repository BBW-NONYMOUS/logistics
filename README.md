# University Logistics Tracking System

Java Swing application backed by MariaDB/MySQL. The attached `logistics_db (2).sql`
is the database source supplied for this project. It has already been imported into
the local MariaDB instance as `logistics_db`.

## Run

### Apache NetBeans

Open this folder in NetBeans with **File > Open Project**. The `pom.xml` makes
it a Maven project. Start MySQL in XAMPP, then click **Run Project** (F6).
The `nbactions.xml` Run action explicitly starts `Login`, and Maven loads the
JDBC driver automatically. If the project was open before the Run action was
added, close and reopen it in NetBeans so F6 picks up the new action.
The Apache web server in XAMPP is not needed because this is a desktop app.

### PowerShell

1. Start MariaDB/MySQL and ensure `logistics_db` exists. For another computer,
   create an empty `logistics_db` database, then import the supplied SQL dump once.
2. Install JDK 17 or newer and MySQL Connector/J. The application defaults to
   `jdbc:mysql://localhost:3306/logistics_db`, user `root`, blank password. Set
   `LOGISTICS_DB_URL`, `LOGISTICS_DB_USER`, and `LOGISTICS_DB_PASSWORD` in the
   environment for a different database account or server.
3. In PowerShell, run
   `powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\run.ps1`.
   If the driver is outside the local Maven cache, pass
   `-JdbcJar C:\path\to\mysql-connector-j.jar`. You can also pass
   `-JavaHome C:\path\to\jdk`.

The login screen is the entry point. Sign in with an existing account in the
database. The supplied dump contains sample accounts but this project does not
publish their passwords.

Public sign-up creates Viewer accounts. Administrators can create Admin or
Supply Personnel accounts from **User → Accounts → Add User**. Inactive accounts
cannot sign in.

To create temporary accounts for all three roles on a local database, run
`powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\setup-demo-accounts.ps1`.
It prints a new random password for `demo_admin`,
`demo_staff`, and `demo_viewer`. Save those passwords privately. Running the
script again resets them. No demo password is stored in the repository.

## Workflow

- **Inbound** receives supplies into the signed-in campus. A campus source is
  debited; supplier and donor sources are external and are not debited.
- **Outbound** sends supplies to another campus. It rejects quantities above
  the source campus's available inventory.
- Each save commits the inventory changes, transaction, reference number, and
  movement history together. A failed save rolls them all back.
- **Campus Supplies** shows the current `inventory` balance. **Transaction**
  shows the movement history. Select Inbound or Outbound and a month, then click
  **Print Report** to save an A4 PDF with reference numbers. The PDF opens in
  the default viewer when supported, where it can be printed.

## Existing data

The supplied dump has inventory balances that differ from sums of its older
transactions (for example, A4 Bond Paper at Access Campus is 8 in `inventory`
but 3 by the recorded movements). The application treats the existing
`inventory` balances as the opening stock. Do not recompute them from the old
transaction rows without checking historical adjustments or missing records.
New movements update both tables together.
