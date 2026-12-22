package app.morphe.extension.qconcursos.patches;

import android.graphics.Rect;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityNodeProvider;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Snapshot of the live Flutter Semantics tree obtained via AccessibilityNodeProvider.
 * Avoids any reliance on obfuscated Flutter SemanticsNode fields or binary ByteBuffer layouts.
 */
public final class SemanticsSnapshot {

    private static final Pattern QUESTION_ID_PATTERN =
            Pattern.compile("Quest[aã]o\\s+Q(\\d+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern COUNTER_PATTERN =
            Pattern.compile("\\b(\\d+)\\s+de\\s+(\\d+)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern DE_TOTAL_PATTERN =
            Pattern.compile("^de\\s+(\\d+)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern PURE_NUMBER_PATTERN =
            Pattern.compile("^0*(\\d{1,5})$");
    private static final Pattern YEAR_PATTERN =
            Pattern.compile("Ano:\\s*(\\d{4})", Pattern.CASE_INSENSITIVE);
    private static final Pattern BANCA_PATTERN =
            Pattern.compile("Banca:\\s*([^\\n]+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern ORGAO_PATTERN =
            Pattern.compile("[OÓ]rg[aã]o:\\s*([^\\n]+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern ALT_LINE_PATTERN =
            Pattern.compile("^([A-E])\\s+(.+)$", Pattern.DOTALL);

    public static final class Node {
        public final int id;
        public final String text;
        public final Rect bounds;
        public final boolean clickable;
        public final boolean editable;
        public final boolean selected;
        public final boolean checked;
        public final boolean enabled;

        public Node(int id, String text, Rect bounds, boolean clickable,
                    boolean editable, boolean selected, boolean checked, boolean enabled) {
            this.id = id;
            this.text = text;
            this.bounds = bounds;
            this.clickable = clickable;
            this.editable = editable;
            this.selected = selected;
            this.checked = checked;
            this.enabled = enabled;
        }
    }

    public static final class QuestionData {
        public long questionId = -1L;
        public String displayId = "";
        public int currentIndex = -1;
        public int totalCount = -1;
        public String materia = "";
        public String assunto = "";
        public String ano = "";
        public String banca = "";
        public String orgao = "";
        public String textoAssociado = "";
        public String enunciado = "";
        public String alternativasHtml = "";
        public String alternativasCompletas = "";
        public String gabarito = "Pendente (resolva no QConcursos)";
        public String gabaritoTexto = "";
        public String url = "";
        public boolean isResolved = false;
    }

    public final List<Node> nodes;

    private SemanticsSnapshot(List<Node> nodes) {
        this.nodes = nodes;
    }

    public static SemanticsSnapshot capture(AccessibilityNodeProvider bridge, Map<?, ?> semanticsTree) {
        List<Node> result = new ArrayList<>();
        if (bridge == null || semanticsTree == null || semanticsTree.isEmpty()) {
            return new SemanticsSnapshot(result);
        }

        List<Integer> ids = new ArrayList<>();
        for (Object key : semanticsTree.keySet()) {
            if (key instanceof Integer) {
                ids.add((Integer) key);
            }
        }

        for (int nodeId : ids) {
            AccessibilityNodeInfo info = null;
            try {
                info = bridge.createAccessibilityNodeInfo(nodeId);
                if (info == null) {
                    continue;
                }
                String label = combineText(info);
                Rect bounds = new Rect();
                info.getBoundsInScreen(bounds);
                boolean editable = info.isEditable()
                        || (info.getClassName() != null
                        && info.getClassName().toString().contains("EditText"));
                if (label.isEmpty() && !editable && !info.isClickable()) {
                    continue;
                }
                result.add(new Node(
                        nodeId,
                        label,
                        bounds,
                        info.isClickable(),
                        editable,
                        info.isSelected(),
                        info.isChecked(),
                        info.isEnabled()
                ));
            } catch (Throwable ignored) {
            } finally {
                if (info != null) {
                    try {
                        info.recycle();
                    } catch (Throwable ignored) {
                    }
                }
            }
        }

        Collections.sort(result, new Comparator<Node>() {
            @Override
            public int compare(Node a, Node b) {
                int dy = Integer.compare(a.bounds.top, b.bounds.top);
                if (Math.abs(a.bounds.top - b.bounds.top) > 12) {
                    return dy;
                }
                return Integer.compare(a.bounds.left, b.bounds.left);
            }
        });

        return new SemanticsSnapshot(result);
    }

    private static String combineText(AccessibilityNodeInfo info) {
        CharSequence text = info.getText();
        CharSequence desc = info.getContentDescription();
        String t = text != null ? text.toString().trim() : "";
        String d = desc != null ? desc.toString().trim() : "";
        if (!t.isEmpty() && !d.isEmpty()) {
            if (t.equals(d) || d.contains(t)) {
                return d;
            }
            if (t.contains(d)) {
                return t;
            }
            return t + "\n" + d;
        }
        return !t.isEmpty() ? t : d;
    }

    public boolean isQuestionScreen() {
        boolean hasQuestionHeader = false;
        boolean hasNavOrAction = false;
        for (Node n : nodes) {
            if (n.text.isEmpty()) {
                continue;
            }
            if (!hasQuestionHeader && QUESTION_ID_PATTERN.matcher(n.text).find()) {
                hasQuestionHeader = true;
            }
            String lower = n.text.toLowerCase(Locale.ROOT);
            if (!hasNavOrAction && (
                    lower.contains("ir para quest")
                            || lower.equals("anterior")
                            || lower.equals("próximo")
                            || lower.equals("proximo")
                            || lower.equals("resolver")
                            || COUNTER_PATTERN.matcher(n.text).find()
            )) {
                hasNavOrAction = true;
            }
            if (hasQuestionHeader && hasNavOrAction) {
                return true;
            }
        }
        return false;
    }

    public Node findGoToQuestionButton() {
        Node best = null;
        for (Node n : nodes) {
            String lower = n.text.toLowerCase(Locale.ROOT);
            if (lower.contains("ir para quest")) {
                if (n.clickable) {
                    return n;
                }
                best = n;
            }
        }
        return best;
    }

    public Node findEditableNode() {
        Node best = null;
        for (Node n : nodes) {
            if (n.editable) {
                if (best == null || n.bounds.bottom > best.bounds.bottom) {
                    best = n;
                }
            }
        }
        return best;
    }

    public Node findConfirmJumpButton(Node editableNode) {
        Node fallback = null;
        for (Node n : nodes) {
            if (n.id == (editableNode != null ? editableNode.id : -1)) {
                continue;
            }
            if (!n.clickable) {
                continue;
            }
            String lower = n.text.trim().toLowerCase(Locale.ROOT);
            if (lower.equals("ir")
                    || lower.equals("confirmar")
                    || lower.equals("ok")
                    || lower.equals("acessar")
                    || lower.equals("continuar")
                    || lower.equals("avançar")
                    || lower.equals("avancar")
                    || lower.equals("ir para questão")
                    || lower.equals("ir para questao")) {
                // Prefer buttons positioned below or near the input field (inside the dialog/sheet)
                if (editableNode == null || n.bounds.top >= editableNode.bounds.top - 40) {
                    return n;
                }
                fallback = n;
            }
        }
        if (fallback != null) {
            return fallback;
        }
        // Fallback: any clickable button below the editable node that isn't "Cancelar" or "Fechar"
        if (editableNode != null) {
            for (Node n : nodes) {
                if (n.clickable && n.id != editableNode.id && n.bounds.top >= editableNode.bounds.bottom - 10) {
                    String lower = n.text.trim().toLowerCase(Locale.ROOT);
                    if (!lower.contains("cancel") && !lower.contains("fechar") && !lower.isEmpty()) {
                        return n;
                    }
                }
            }
        }
        return null;
    }

    public QuestionData extractQuestionData() {
        QuestionData data = new QuestionData();
        int headerBottom = 0;
        int resolverTop = Integer.MAX_VALUE;
        int metaBottom = 0;

        // First pass: extract header, counter, metadata, and layout landmarks
        for (Node n : nodes) {
            String txt = n.text.trim();
            if (txt.isEmpty()) {
                continue;
            }
            Matcher qm = QUESTION_ID_PATTERN.matcher(txt);
            if (qm.find()) {
                try {
                    data.questionId = Long.parseLong(qm.group(1));
                    data.displayId = "Q" + qm.group(1);
                    data.url = "https://www.qconcursos.com/questoes-de-concursos/questoes/" + qm.group(1);
                } catch (NumberFormatException ignored) {
                }
                headerBottom = Math.max(headerBottom, n.bounds.bottom);
                // Sometimes "Questão Q4459484\nEconomia" are in the same node
                String[] lines = txt.split("\\r?\\n");
                if (lines.length >= 2 && data.materia.isEmpty()) {
                    data.materia = lines[1].trim();
                }
                continue;
            }

            Matcher cm = COUNTER_PATTERN.matcher(txt);
            if (cm.find() && data.totalCount < 0) {
                try {
                    data.currentIndex = Integer.parseInt(cm.group(1));
                    data.totalCount = Integer.parseInt(cm.group(2));
                } catch (NumberFormatException ignored) {
                }
                continue;
            }

            // Handle split counter nodes: "01" and "de 71" as separate Text widgets on the same row
            Matcher dtm = DE_TOTAL_PATTERN.matcher(txt);
            if (dtm.matches() && data.totalCount < 0) {
                try {
                    data.totalCount = Integer.parseInt(dtm.group(1));
                    for (Node prev : nodes) {
                        if (prev == n) continue;
                        if (Math.abs(prev.bounds.top - n.bounds.top) <= 80
                                && prev.bounds.left <= n.bounds.left) {
                            Matcher pm = PURE_NUMBER_PATTERN.matcher(prev.text.trim());
                            if (pm.matches()) {
                                data.currentIndex = Integer.parseInt(pm.group(1));
                                break;
                            }
                        }
                    }
                } catch (NumberFormatException ignored) {
                }
                continue;
            }

            Matcher ym = YEAR_PATTERN.matcher(txt);
            if (ym.find()) {
                data.ano = ym.group(1).trim();
                metaBottom = Math.max(metaBottom, n.bounds.bottom);
            }
            Matcher bm = BANCA_PATTERN.matcher(txt);
            if (bm.find()) {
                String b = bm.group(1).trim();
                int idxOrgao = b.toLowerCase(Locale.ROOT).indexOf("órgão:");
                if (idxOrgao < 0) idxOrgao = b.toLowerCase(Locale.ROOT).indexOf("orgao:");
                if (idxOrgao > 0) b = b.substring(0, idxOrgao).trim();
                data.banca = b;
                metaBottom = Math.max(metaBottom, n.bounds.bottom);
            }
            Matcher om = ORGAO_PATTERN.matcher(txt);
            if (om.find()) {
                data.orgao = om.group(1).trim();
                metaBottom = Math.max(metaBottom, n.bounds.bottom);
            }

            String lower = txt.toLowerCase(Locale.ROOT);
            if (lower.equals("resolver") || lower.contains("ir para quest") || lower.equals("anterior")) {
                resolverTop = Math.min(resolverTop, n.bounds.top);
            }

            // Detect resolved state & gabarito text on screen
            if (lower.contains("você acertou") || lower.contains("voce acertou")
                    || lower.contains("você errou") || lower.contains("voce errou")
                    || lower.contains("parabéns") || lower.contains("parabens")
                    || lower.contains("gabarito")
                    || lower.contains("resposta correta")) {
                data.isResolved = true;
                String parsedGab = extractGabaritoFromText(txt);
                if (!parsedGab.isEmpty()) {
                    data.gabarito = parsedGab;
                    data.gabaritoTexto = txt;
                }
            }
        }

        // Second pass: materia (if separate node near header), enunciado, and alternatives
        List<String> enunciadoParts = new ArrayList<>();
        List<String> alternativesHtml = new ArrayList<>();
        List<String> alternativesPlain = new ArrayList<>();

        String pendingLetter = null;
        for (Node n : nodes) {
            String txt = n.text.trim();
            if (txt.isEmpty()) {
                continue;
            }
            String lower = txt.toLowerCase(Locale.ROOT);

            // Separate materia node right below Questão Q...
            if (data.materia.isEmpty() && headerBottom > 0
                    && n.bounds.top >= headerBottom - 10 && n.bounds.top <= headerBottom + 90
                    && !COUNTER_PATTERN.matcher(txt).find()
                    && !lower.contains("recursos")
                    && !QUESTION_ID_PATTERN.matcher(txt).find()) {
                data.materia = txt;
                continue;
            }

            // Skip header/nav/chrome nodes
            if (QUESTION_ID_PATTERN.matcher(txt).find()
                    || COUNTER_PATTERN.matcher(txt).find()
                    || DE_TOTAL_PATTERN.matcher(txt).matches()
                    || (PURE_NUMBER_PATTERN.matcher(txt).matches() && n.bounds.top < metaBottom)
                    || YEAR_PATTERN.matcher(txt).find()
                    || BANCA_PATTERN.matcher(txt).find()
                    || ORGAO_PATTERN.matcher(txt).find()
                    || lower.equals("recursos")
                    || lower.equals("+ recursos")
                    || lower.equals("texto associado")
                    || lower.equals("resolver")
                    || lower.equals("anterior")
                    || lower.equals("próximo")
                    || lower.equals("proximo")
                    || lower.contains("ir para quest")
                    || txt.equals(data.materia)) {
                continue;
            }

            if (n.bounds.top >= resolverTop) {
                continue;
            }

            // Single letter alternative badge ("A", "B", "C", "D", "E")
            if (txt.length() == 1 && "ABCDE".indexOf(txt.charAt(0)) >= 0) {
                pendingLetter = txt;
                continue;
            }

            // Alternative combined in one node ("C Certo" or "A Texto...")
            Matcher am = ALT_LINE_PATTERN.matcher(txt);
            if (am.matches() && (n.clickable || txt.length() < 400)) {
                String letter = am.group(1);
                String body = am.group(2).trim();
                alternativesHtml.add("<p><strong>" + escapeHtml(letter) + ")</strong> " + escapeHtml(body) + "</p>");
                alternativesPlain.add(letter + ") " + body);
                pendingLetter = null;
                continue;
            }

            // Alternative body immediately following a letter badge
            if (pendingLetter != null) {
                alternativesHtml.add("<p><strong>" + escapeHtml(pendingLetter) + ")</strong> " + escapeHtml(txt) + "</p>");
                alternativesPlain.add(pendingLetter + ") " + txt);
                pendingLetter = null;
                continue;
            }

            // Otherwise, if below metadata (or header), treat as enunciado
            int minBodyTop = metaBottom > 0 ? metaBottom - 10 : headerBottom;
            if (n.bounds.top >= minBodyTop && txt.length() >= 8) {
                enunciadoParts.add(txt);
            }
        }

        if (!enunciadoParts.isEmpty()) {
            StringBuilder sb = new StringBuilder();
            for (String part : enunciadoParts) {
                sb.append("<p>").append(escapeHtml(part)).append("</p>\n");
            }
            data.enunciado = sb.toString().trim();
        }
        if (!alternativesHtml.isEmpty()) {
            StringBuilder sbHtml = new StringBuilder();
            StringBuilder sbPlain = new StringBuilder();
            for (int i = 0; i < alternativesHtml.size(); i++) {
                sbHtml.append(alternativesHtml.get(i)).append("\n");
                sbPlain.append(alternativesPlain.get(i)).append("\n");
            }
            data.alternativasHtml = sbHtml.toString().trim();
            data.alternativasCompletas = sbPlain.toString().trim();
        }

        return data;
    }

    private static String extractGabaritoFromText(String txt) {
        Pattern p = Pattern.compile(
                "(?:gabarito|resposta correta|alternativa correta)[^A-Za-z0-9]{0,6}(?:(?:a\\s+)?letra\\s+)?([A-E]\\b|Certo|Errado)",
                Pattern.CASE_INSENSITIVE
        );
        Matcher m = p.matcher(txt);
        if (m.find()) {
            return m.group(1).trim();
        }
        return "";
    }

    public static String escapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }
}
