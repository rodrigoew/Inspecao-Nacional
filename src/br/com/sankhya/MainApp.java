package br.com.sankhya;

import java.math.BigDecimal;
import java.sql.Connection;

import javax.mail.Message;
import javax.mail.Session;

import br.com.sankhya.db.DB;
import br.com.sankhya.extensions.actionbutton.AcaoRotinaJava;
import br.com.sankhya.extensions.actionbutton.ContextoAcao;
import br.com.sankhya.extensions.actionbutton.Registro;
import br.com.sankhya.util.ConsultaDB;
import br.com.sankhya.util.DevUtil;

public class MainApp implements AcaoRotinaJava {

    public void doAction(ContextoAcao ctx) throws Exception {

        Registro[] linha = ctx.getLinhas();

        if (linha == null || linha.length == 0) {
            ctx.mostraErro("Nenhum pedido selecionado!");
            return;
        }

        if (linha.length > 1) {
            ctx.mostraErro("Selecione apenas um pedido!");
            return;
        }

        Connection conn = null;

        try {
            conn = DB.getConnectionProd();

            if (conn == null) {
                throw new Exception("Conexão com o banco não foi estabelecida.");
            }

            Object nuinsObj = linha[0].getCampo("NUINS");
            Object nfObj = linha[0].getCampo("NF");

            if (nuinsObj == null) {
                throw new Exception("Campo NUINS não encontrado ou nulo.");
            }

            if (nfObj == null) {
                throw new Exception("Campo NF não encontrado ou nulo.");
            }

            int nuins = ((BigDecimal) nuinsObj).intValue();
            int nf = ((BigDecimal) nfObj).intValue();

            String jrxml = "/home/mgeweb/modelos/InspecaoEntradaNacional/inspencao_entrada_nacional.jrxml";
            String pdf = DevUtil.geraPdf(jrxml, nuins, conn);

            ConsultaDB.updateInspecaoCab(conn, nuins);

            Session session = DevUtil.getSession();
            Message message = DevUtil.PreparaMensagem(session, pdf, nuins, nf);

            DevUtil.sendEmail(message, session);

            ctx.setMensagemRetorno("Inspeção Nacional Finalizada!!");

        } catch (Exception e) {
            e.printStackTrace();
            throw new Exception("Erro ao executar a finalização da inspeção: " + e.getMessage(), e);
        } finally {
            try {
                if (conn != null) {
                    conn.close();
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }
}