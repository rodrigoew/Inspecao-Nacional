package br.com.sankhya.util;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

import javax.mail.Address;
import javax.mail.Authenticator;
import javax.mail.BodyPart;
import javax.mail.Message;
import javax.mail.MessagingException;
import javax.mail.Multipart;
import javax.mail.PasswordAuthentication;
import javax.mail.Session;
import javax.mail.internet.InternetAddress;
import javax.mail.internet.MimeBodyPart;
import javax.mail.internet.MimeMessage;
import javax.mail.internet.MimeMultipart;

import net.sf.jasperreports.engine.JRExporter;
import net.sf.jasperreports.engine.JRExporterParameter;
import net.sf.jasperreports.engine.JasperCompileManager;
import net.sf.jasperreports.engine.JasperFillManager;
import net.sf.jasperreports.engine.JasperPrint;
import net.sf.jasperreports.engine.JasperReport;
import net.sf.jasperreports.engine.export.JRPdfExporter;

public class DevUtil {

    private static final String CLIENT_ID = "";
    private static final String CLIENT_SECRET = "";
    private static final String TENANT_ID = ""; //id da Microsoft

    private static String cachedToken = null;
    private static long tokenExpiryTime = 0;
    private static final List<String> attachmentsList = new ArrayList<String>();

    public static String geraPdf(String jrxml, Integer nuins, Connection conn) {
        String file = null;

        try {
            @SuppressWarnings({ "unchecked", "rawtypes" })
            Map<String, Object> parametros = new HashMap();

            parametros.put("NUINS", String.valueOf(nuins));

            file = "/home/mgeweb/modelos/InspecaoEntradaNacional/InspecoesFinalizadas/Inspecao-" + nuins + ".pdf";

            JasperReport jasper = JasperCompileManager.compileReport(jrxml);
            JasperPrint print = JasperFillManager.fillReport(jasper, parametros, conn);

            try (OutputStream saida = new FileOutputStream(file)) {
                JRExporter exporter = new JRPdfExporter();
                exporter.setParameter(JRExporterParameter.JASPER_PRINT, print);
                exporter.setParameter(JRExporterParameter.OUTPUT_STREAM, saida);
                exporter.exportReport();
                saida.flush();
            }

        } catch (Exception e) {
            throw new RuntimeException("Erro ao gerar relatorio " + e.getMessage(), e);
        }

        return file;
    }

    public static Message PreparaMensagem(Session session, String pdf, Integer nuins, Integer nf)
            throws IOException, MessagingException {

        Message message = new MimeMessage(session);

        message.addHeader("Content-type", "text/HTML; charset=UTF-8");
        message.addHeader("format", "flowed");
        message.addHeader("Content-Transfer-Encoding", "8bit");

        message.setFrom(new InternetAddress("naoresponder@medika.com.br", "Nao Responder"));

        Address[] toUser = InternetAddress.parse("sfa@medika.com.br");
        message.setRecipients(Message.RecipientType.TO, toUser);

        Address[] ccUser = InternetAddress.parse("inspecaoentrada@medika.com.br");
        message.setRecipients(Message.RecipientType.CC, ccUser);

        String assunto = "Finalização de Inspeção de Entrada - Nacional: " + nf;
        message.setSubject(assunto);

        BodyPart messageBodyPart1 = new MimeBodyPart();
        String msg = Corpo.Msg(nuins, nf);
        messageBodyPart1.setContent(msg, "text/html; charset=UTF-8");
        messageBodyPart1.setHeader("Content-Type", "text/html; charset=UTF-8");
        messageBodyPart1.setHeader("Content-Transfer-Encoding", "quoted-printable");

        File file = new File(pdf);

        MimeBodyPart messageBodyPart2 = new MimeBodyPart();
        messageBodyPart2.attachFile(file);

        Multipart multipart = new MimeMultipart();
        multipart.addBodyPart(messageBodyPart1);
        multipart.addBodyPart(messageBodyPart2);

        message.setContent(multipart);
        message.saveChanges();

        return message;
    }

    private static String extractEmailFromAddress(String address) {
        if (address.contains("<")) {
            address = address.substring(address.indexOf("<") + 1, address.indexOf(">"));
        }
        return address.replace("\"", "").trim();
    }

    private static String escapeJson(String text) {
        if (text == null) {
            return "";
        }

        text = text.replace("\\", "\\\\");
        text = text.replace("\"", "\\\"");
        text = text.replace("\n", "\\n").replace("\r", "\\r").replace("\t", "\\t").replace("\b", "\\b")
                .replace("\f", "\\f");
        text = text.replace("\u2028", "\\u2028").replace("\u2029", "\\u2029");

        return text;
    }

    private static void processAttachment(BodyPart part) throws MessagingException, IOException {
        try (java.io.InputStream inputStream = part.getInputStream();
             ByteArrayOutputStream buffer = new ByteArrayOutputStream()) {

            byte[] data = new byte[8192];
            int bytesRead;

            while ((bytesRead = inputStream.read(data)) != -1) {
                buffer.write(data, 0, bytesRead);
            }

            byte[] fileBytes = buffer.toByteArray();

            if (fileBytes.length == 0) {
                throw new IOException("Anexo vazio: " + part.getFileName());
            }

            String base64Content = Base64.getEncoder().encodeToString(fileBytes);

            StringBuilder attachmentJson = new StringBuilder();
            attachmentJson.append("{\n");
            attachmentJson.append("        \"@odata.type\": \"#microsoft.graph.fileAttachment\",\n");
            attachmentJson.append("        \"name\": \"").append(escapeJson(part.getFileName())).append("\",\n");

            String mimeType = part.getContentType();
            if (mimeType == null || mimeType.isEmpty()) {
                mimeType = "application/octet-stream";
            }

            attachmentJson.append("        \"contentType\": \"").append(escapeJson(mimeType)).append("\",\n");
            attachmentJson.append("        \"contentBytes\": \"").append(base64Content).append("\"\n");
            attachmentJson.append("      }");

            attachmentsList.add(attachmentJson.toString());
        }
    }

    private static String readInputStreamToString(java.io.InputStream is, String charset) throws IOException {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(is, charset))) {
            StringBuilder content = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                content.append(line).append("\n");
            }
            return content.toString();
        }
    }

    private static String extractHtmlAndProcessAttachments(Message emailMessage)
            throws MessagingException, IOException {

        StringBuilder htmlContent = new StringBuilder();
        Object content = emailMessage.getContent();

        if (content instanceof Multipart) {
            Multipart multipart = (Multipart) content;

            for (int i = 0; i < multipart.getCount(); i++) {
                BodyPart part = multipart.getBodyPart(i);
                String contentType = part.getContentType();
                String disposition = part.getDisposition();
                String fileName = part.getFileName();

                if (contentType != null
                        && contentType.toLowerCase().contains("text/html")
                        && (disposition == null || "inline".equalsIgnoreCase(disposition))) {

                    Object partContent = part.getContent();

                    if (partContent instanceof String) {
                        htmlContent.append((String) partContent);
                    } else if (partContent instanceof java.io.InputStream) {
                        java.io.InputStream is = (java.io.InputStream) partContent;
                        String html = readInputStreamToString(is, "UTF-8");
                        htmlContent.append(html);
                    }

                    continue;
                }

                if (fileName != null) {
                    processAttachment(part);
                }
            }
        } else if (content instanceof String) {
            htmlContent.append((String) content);
        }

        if (htmlContent.length() == 0) {
            htmlContent.append("<p>Email</p>");
        }

        return htmlContent.toString();
    }

    private static String createRecipientsJson(Address[] addresses) {
        if (addresses == null || addresses.length == 0) {
            return "[]";
        }

        StringBuilder json = new StringBuilder("[");
        for (int i = 0; i < addresses.length; i++) {
            if (i > 0) {
                json.append(", ");
            }

            String email = extractEmailFromAddress(addresses[i].toString());
            json.append("{\n        \"emailAddress\": {\n          \"address\": \"")
                .append(escapeJson(email))
                .append("\"\n        }\n      }");
        }
        json.append("]");

        return json.toString();
    }

    private static String buildValidJsonPayload(Message emailMessage, String htmlContent)
            throws MessagingException, IOException {

        StringBuilder json = new StringBuilder();
        json.append("{\n");
        json.append("  \"message\": {\n");

        json.append("    \"subject\": \"").append(escapeJson(emailMessage.getSubject())).append("\",\n");

        json.append("    \"body\": {\n");
        json.append("      \"contentType\": \"HTML\",\n");
        json.append("      \"content\": \"").append(escapeJson(htmlContent)).append("\"\n");
        json.append("    }");

        Address[] toRecipients = emailMessage.getRecipients(Message.RecipientType.TO);
        if (toRecipients != null && toRecipients.length > 0) {
            json.append(",\n");
            json.append("    \"toRecipients\": ").append(createRecipientsJson(toRecipients));
        }

        Address[] ccRecipients = emailMessage.getRecipients(Message.RecipientType.CC);
        if (ccRecipients != null && ccRecipients.length > 0) {
            json.append(",\n");
            json.append("    \"ccRecipients\": ").append(createRecipientsJson(ccRecipients));
        }

        Address[] bccRecipients = emailMessage.getRecipients(Message.RecipientType.BCC);
        if (bccRecipients != null && bccRecipients.length > 0) {
            json.append(",\n");
            json.append("    \"bccRecipients\": ").append(createRecipientsJson(bccRecipients));
        }

        if (!attachmentsList.isEmpty()) {
            json.append(",\n");
            json.append("    \"attachments\": [\n");

            for (int i = 0; i < attachmentsList.size(); i++) {
                if (i > 0) {
                    json.append(",\n");
                }
                json.append("      ").append(attachmentsList.get(i));
            }

            json.append("\n    ]");
        }

        json.append("\n  },\n");
        json.append("  \"saveToSentItems\": true\n");
        json.append("}");

        return json.toString();
    }

    private static void validateJson(String json) throws Exception {
        if (!json.trim().startsWith("{")) {
            throw new Exception("JSON não começa com {");
        }

        if (!json.trim().endsWith("}")) {
            throw new Exception("JSON não termina com }");
        }

        int quoteCount = 0;
        boolean escaped = false;

        for (int i = 0; i < json.length(); i++) {
            char c = json.charAt(i);

            if (c == '\\' && !escaped) {
                escaped = true;
                continue;
            }

            if (c == '"' && !escaped) {
                quoteCount++;
            }

            escaped = false;
        }

        if (quoteCount % 2 != 0) {
            throw new Exception("Número ímpar de aspas no JSON: " + quoteCount);
        }
    }

    private static void sendGraphRequest(String senderEmail, String jsonPayload, String accessToken) throws Exception {

        HttpURLConnection conn = null;
        BufferedReader reader = null;

        try {
            String urlStr = "https://graph.microsoft.com/v1.0/users/" + URLEncoder.encode(senderEmail, "UTF-8")
                    + "/sendMail";

            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setRequestProperty("Authorization", "Bearer " + accessToken);
            conn.setDoOutput(true);
            conn.setConnectTimeout(30000);
            conn.setReadTimeout(60000);

            try (OutputStream os = conn.getOutputStream()) {
                os.write(jsonPayload.getBytes(StandardCharsets.UTF_8));
            }

            int statusCode = conn.getResponseCode();
            if (statusCode >= 200 && statusCode < 300) {
                reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8));
                while (reader.readLine() != null) {
                }
            } else {
                reader = new BufferedReader(new InputStreamReader(conn.getErrorStream(), StandardCharsets.UTF_8));
                StringBuilder errorResponse = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    errorResponse.append(line);
                }
                throw new Exception("Erro Graph API: HTTP " + statusCode + " - " + errorResponse.toString());
            }

        } finally {
            if (reader != null) {
                try {
                    reader.close();
                } catch (IOException e) {
                }
            }
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    public static void sendEmail(Message message, Session session) throws Exception {
        try {
            attachmentsList.clear();

            String remetenteEmail = extractEmailFromAddress(message.getFrom()[0].toString());
            String htmlContent = extractHtmlAndProcessAttachments(message);
            String jsonPayload = buildValidJsonPayload(message, htmlContent);

            validateJson(jsonPayload);

            String accessToken = getAccessToken();
            sendGraphRequest(remetenteEmail, jsonPayload, accessToken);
        } finally {
            attachmentsList.clear();
        }
    }

    public static Session getSession() {
        Properties props = new Properties();

        props.put("mail.smtp.host", "smtp.office365.com");
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.port", "587");

        Authenticator auth = new Authenticator() {
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication("naoresponder@medika.com.br", "Mdk@2025!");
            }
        };

        Session session = Session.getInstance(props, auth);
        session = Session.getInstance(props, auth);
        session.setDebug(false);

        return session;
    }

    private static synchronized String getAccessToken() throws Exception {
        if (cachedToken != null && System.currentTimeMillis() < tokenExpiryTime) {
            return cachedToken;
        }

        String tokenUrl = "https://login.microsoftonline.com/" + TENANT_ID + "/oauth2/v2.0/token";

        HttpURLConnection conn = null;
        BufferedReader reader = null;

        try {
            conn = (HttpURLConnection) new URL(tokenUrl).openConnection();
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
            conn.setDoOutput(true);

            String requestBody = "grant_type=client_credentials"
                    + "&client_id=" + URLEncoder.encode(CLIENT_ID, "UTF-8")
                    + "&client_secret=" + URLEncoder.encode(CLIENT_SECRET, "UTF-8")
                    + "&scope=" + URLEncoder.encode("https://graph.microsoft.com/.default", "UTF-8");

            try (OutputStream os = conn.getOutputStream()) {
                os.write(requestBody.getBytes(StandardCharsets.UTF_8));
            }

            int statusCode = conn.getResponseCode();
            String responseText;

            if (statusCode == 200) {
                reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8));
                StringBuilder response = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    response.append(line);
                }
                responseText = response.toString();
            } else {
                reader = new BufferedReader(new InputStreamReader(conn.getErrorStream(), StandardCharsets.UTF_8));
                StringBuilder errorResponse = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    errorResponse.append(line);
                }
                responseText = errorResponse.toString();
                throw new Exception("Falha ao obter token: HTTP " + statusCode + " - " + responseText);
            }

            int tokenStart = responseText.indexOf("\"access_token\":\"") + 16;
            int tokenEnd = responseText.indexOf("\"", tokenStart);

            if (tokenStart > 15 && tokenEnd > tokenStart) {
                cachedToken = responseText.substring(tokenStart, tokenEnd);

                int expiresStart = responseText.indexOf("\"expires_in\":") + 13;
                int expiresEnd = responseText.indexOf(",", expiresStart);
                int expiresIn = 3600;

                if (expiresStart > 12 && expiresEnd > expiresStart) {
                    String expiresStr = responseText.substring(expiresStart, expiresEnd);
                    expiresIn = Integer.parseInt(expiresStr.trim());
                }

                tokenExpiryTime = System.currentTimeMillis() + ((expiresIn - 600) * 1000L);

                return cachedToken;
            } else {
                throw new Exception("Token não encontrado na resposta");
            }

        } finally {
            if (reader != null) {
                try {
                    reader.close();
                } catch (IOException e) {
                }
            }
            if (conn != null) {
                conn.disconnect();
            }
        }
    }
}