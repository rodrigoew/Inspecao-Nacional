package br.com.sankhya.util;

public class Corpo {

    public static String Msg(Integer nuins, Integer nf) {

        StringBuilder msg = new StringBuilder();

        msg.append("<html>");
        msg.append("<body>");
        msg.append("<p>A Inspeção de Entrada Nacional do Processo Nº ")
           .append(nuins)
           .append(" e NF ")
           .append(nf)
           .append(" foi finalizada.</p>");

        msg.append("<p>Acesse a tela Inspeção de Entrada - Nacional.</p>");

        msg.append("</body>");
        msg.append("</html>");

        return msg.toString();
    }
}