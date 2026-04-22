package br.com.sankhya.util;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

public class ConsultaDB {

    public static void updateInspecaoCab(Connection conn, Integer nuins) throws SQLException {

        PreparedStatement st = conn.prepareStatement(
                "UPDATE AD_INSNACCAB " +
                "SET DHFINALIZACAO = GETDATE(), STATUS = 1 " +
                "WHERE NUINS = ?");

        st.setInt(1, nuins);
        st.executeUpdate();
        st.close();
    }
}