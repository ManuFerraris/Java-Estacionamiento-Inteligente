package estacionamiento.util;

/**
 * Utilidad centralizada para escapar salidas dinámicas en vistas JSP
 * y prevenir ataques XSS (Stored, Reflected y Attribute Injection).
 */
public final class HtmlEscapeUtil {

    private HtmlEscapeUtil() {}

    /**
     * Escapa caracteres peligrosos en contextos HTML y atributos HTML
     * (&amp;, &lt;, &gt;, &quot;, &#x27;, &#x2F;).
     */
    public static String escapeHtml(Object valor) {
        if (valor == null) {
            return "";
        }
        String texto = valor.toString();
        if (texto.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder(texto.length() + 16);
        for (int i = 0; i < texto.length(); i++) {
            char c = texto.charAt(i);
            switch (c) {
                case '&':
                    sb.append("&amp;");
                    break;
                case '<':
                    sb.append("&lt;");
                    break;
                case '>':
                    sb.append("&gt;");
                    break;
                case '"':
                    sb.append("&quot;");
                    break;
                case '\'':
                    sb.append("&#x27;");
                    break;
                case '/':
                    sb.append("&#x2F;");
                    break;
                default:
                    sb.append(c);
            }
        }
        return sb.toString();
    }
}
