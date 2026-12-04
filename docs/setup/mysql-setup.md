# PaySplit — MySQL Development Setup

## 1. Purpose

This guide documents the local MySQL setup required to run the PaySplit Spring Boot application during development.

## 2. Technology

- Database: MySQL Community Server
- Version: 8.0.46
- Port: 3306
- Database: paysplit
- Database user: root
- Operating system: Windows
- MySQL service: MySQL80

## 3. MySQL Server Configuration

MySQL Server was present on the development machine, but the server was not initially configured as a Windows service.

The MySQL client was installed, but attempts to connect to the server failed with:

`ERROR 2003 (HY000): Can't connect to MySQL server on 'localhost:3306' (10061)`

### Resolution

The existing installation was configured through MySQL Installer:

1. Open MySQL Installer - Community.
2. Select MySQL Server 8.0.
3. Choose Reconfigure.
4. Keep port 3306.
5. Set the root account password.
6. Configure MySQL Server as a Windows service.
7. Set the service name to MySQL80.
8. Enable startup at system boot.
9. Execute the configuration and finish after successful completion.

No server reinstall was required.

## 4. Verification

Connect through the MySQL CLI:

```bash
mysql -u root -p
```

Verify the server version:

```sql
SELECT VERSION();
```

List available databases:

```sql
SHOW DATABASES;
```

## 5. PaySplit Database

Create the application database if it does not already exist:

```sql
CREATE DATABASE paysplit;
```

Verify:

```sql
SHOW DATABASES;
```

## 6. Spring Boot Configuration

The application uses the following configuration in `src/main/resources/application.properties`:

```properties
spring.application.name=paysplit

spring.datasource.url=jdbc:mysql://localhost:3306/paysplit
spring.datasource.username=${DB_USERNAME}
spring.datasource.password=${DB_PASSWORD}

spring.jpa.hibernate.ddl-auto=update
spring.jpa.show-sql=true
spring.jpa.properties.hibernate.format_sql=true
```

Database credentials are supplied through environment variables rather than committed to source control.

## 7. Environment Variables

A local `.env` file may be used to store development credentials:

```dotenv
DB_USERNAME=root
DB_PASSWORD=my_mysql_password
```

Ensure `.env` is included in `.gitignore`.

Note: Spring Boot does not automatically load a plain `.env` file. The variables must be made available to the application through the terminal or another environment-loading mechanism.

### Windows Command Prompt (CMD)

```cmd
set DB_USERNAME=root
set DB_PASSWORD=your_mysql_password
```

### Windows PowerShell

```powershell
$env:DB_USERNAME="root"
$env:DB_PASSWORD="your_mysql_password"
```

These commands set variables for the current terminal session.

## 8. Run PaySplit

From the project root:

```cmd
mvnw.cmd spring-boot:run
```

Spring Boot should connect to the local MySQL server and initialize its application context.

## 9. Security Notes

- Never commit database passwords to GitHub.
- Do not use the MySQL root account as the application's production database user.
- Use a dedicated database account with restricted privileges in production.
- Database schema changes should eventually be managed through migrations rather than Hibernate automatic updates.
- Keep development and production credentials separate.

## 10. Troubleshooting

### Connection refused

Error:

`ERROR 2003 (HY000): Can't connect to MySQL server on 'localhost:3306' (10061)`

Possible cause: MySQL Server is not running or has not been configured as a service.

Check the service:

```powershell
Get-Service MySQL80
```

### Database connection configuration failure

Error:

`Failed to configure a DataSource: 'url' attribute is not specified`

Check that the datasource URL, username, password, and environment variables are configured correctly.

### CMD versus PowerShell

CMD uses:

```cmd
set DB_USERNAME=root
```

PowerShell uses:

```powershell
$env:DB_USERNAME="root"
```

The syntax differs between the two shells.
