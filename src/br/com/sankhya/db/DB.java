package br.com.sankhya.db;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

public class DB {

    private static Connection conn = null;

    public static Connection getConnectionProd() throws DbException, ClassNotFoundException {
        if (conn == null) {
            try {
                String db_connect_string = "jdbc:sqlserver://192.168.0.5:1433;DatabaseName=SANKHYA_prod;";
                String db_userid = "sankhya";
                String db_password = "gap951753";

                conn = DriverManager.getConnection(db_connect_string, db_userid, db_password);

            } catch (SQLException e) {
                throw new DbException(e.getMessage(), e);
            }
        }
        return conn;
    }

    public static Connection getConnectionTest() throws DbException, ClassNotFoundException {
        if (conn == null) {
            try {
                String db_connect_string = "jdbc:sqlserver://192.168.0.15:1433;DatabaseName=SANKHYA_TREINA;";
                String db_userid = "sankhya";
                String db_password = "gap951753";

                conn = DriverManager.getConnection(db_connect_string, db_userid, db_password);

            } catch (SQLException e) {
                throw new DbException(e.getMessage(), e);
            }
        }
        return conn;
    }

    public static void closeConnection(Connection conn) {
        if (conn != null) {
            try {
                if (!conn.isClosed()) {
                    conn.close();
                }
            } catch (SQLException e) {
                e.printStackTrace();
            }
        }
    }

    public static void closeStatement(Statement st) {
        if (st != null) {
            try {
                st.close();
            } catch (SQLException e) {
                e.printStackTrace();
            }
        }
    }

    public static void closeResultSet(ResultSet rs) {
        if (rs != null) {
            try {
                rs.close();
            } catch (SQLException e) {
                e.printStackTrace();
            }
        }
    }
}