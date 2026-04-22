package br.com.sankhya;

import java.io.IOException;
import java.sql.Connection;

import javax.mail.Message;
import javax.mail.MessagingException;
import javax.mail.Session;

import br.com.sankhya.db.DB;
import br.com.sankhya.util.ConsultaDB;
import br.com.sankhya.util.DevUtil;

public class MainAppTestes {

    public static void main(String[] args) throws IOException, MessagingException {

        Connection conn = null;

        try {
            conn = DB.getConnectionTest();

            if (conn == null) {
                throw new RuntimeException("Conexão de teste não foi aberta.");
            }

            int nuins = 39; // ajuste para teste
            int nf = 11051;

            String jrxml = "/home/mgeweb/modelos/InspecaoEntradaNacional/inspencao_entrada_nacional.jrxml";

            String pdf = DevUtil.geraPdf(jrxml, nuins, conn);

            System.out.println("PDF gerado em: " + pdf);

            Session session = DevUtil.getSession();
            Message message = DevUtil.PreparaMensagem(session, pdf, nuins, nf);

            // Descomentar se quiser testar envio
            // DevUtil.sendEmail(message, session);

        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            DB.closeConnection(conn);
        }
    }
}