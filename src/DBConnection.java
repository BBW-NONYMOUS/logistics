import java.sql.Connection;
import java.sql.DriverManager;

public class DBConnection {
    public static Connection getConnection(){
        try {
            String url = System.getenv().getOrDefault("LOGISTICS_DB_URL", "jdbc:mysql://localhost:3306/logistics_db");
            String user = System.getenv().getOrDefault("LOGISTICS_DB_USER", "root");
            String password = System.getenv().getOrDefault("LOGISTICS_DB_PASSWORD", "");
            return DriverManager.getConnection(url, user, password);
        } catch (Exception e){
            throw new IllegalStateException("Cannot connect to logistics_db. Check MariaDB and LOGISTICS_DB settings.", e);
        }
        
    }
    
}
