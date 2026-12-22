package app.morphe.extension.qconcursos.patches;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.widget.Toast;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Exports the current QConcursos question to AnkiDroid using Android Intents
 * (ACTION_SEND with EXTRA_SUBJECT = Front, EXTRA_TEXT = Back), matching tec-tools formatting.
 */
public final class AnkiDroidExporter {

    private static final String DEFAULT_ANKI_PACKAGE = "com.ichi2.anki";

    private static final String DEFAULT_FRONT_TEMPLATE =
            "<h3>{{materia}}</h3>\n"
                    + "<h4>{{assunto}}</h4>\n"
                    + "<p><strong>Questão:</strong> {{id}} ({{banca}} / {{ano}} - {{orgao}})</p>\n"
                    + "<div class=\"enunciado\">{{enunciado}}</div>\n"
                    + "<hr>\n"
                    + "<div class=\"alternativas\">{{alternativas}}</div>";

    private static final String DEFAULT_BACK_TEMPLATE =
            "<h3>Gabarito: {{gabarito}}</h3>\n"
                    + "<div class=\"gabarito-texto\">{{gabarito_texto}}</div>\n"
                    + "<hr>\n"
                    + "<p><small><a href=\"{{url}}\">Ver no QConcursos</a></small></p>";

    private AnkiDroidExporter() {
    }

    /**
     * Patched at build time if the user customizes the AnkiDroid package option.
     */
    public static String getAnkiPackage() {
        return DEFAULT_ANKI_PACKAGE;
    }

    /**
     * Patched at build time if the user customizes the Front template option.
     */
    public static String getFrontTemplate() {
        return DEFAULT_FRONT_TEMPLATE;
    }

    /**
     * Patched at build time if the user customizes the Back template option.
     */
    public static String getBackTemplate() {
        return DEFAULT_BACK_TEMPLATE;
    }

    public static void exportQuestion(Activity activity, SemanticsSnapshot.QuestionData data) {
        if (activity == null || data == null) {
            return;
        }

        // Enrich with local SQLite data if the notebook was downloaded (zero network requests)
        LocalNotebookStore.enrichQuestionFromLocalDb(activity, data);

        if (data.gabarito != null && data.gabarito.toLowerCase().contains("pendente")) {
            Toast.makeText(
                    activity,
                    "Dica: resolva a questão para incluir o gabarito oficial.",
                    Toast.LENGTH_SHORT
            ).show();
        }

        String front = renderTemplate(getFrontTemplate(), data);
        String back = renderTemplate(getBackTemplate(), data);

        if (front.trim().isEmpty()) {
            front = !data.enunciado.isEmpty() ? data.enunciado : ("Questão " + data.displayId);
        }
        if (back.trim().isEmpty()) {
            back = "Gabarito: " + (data.gabarito != null ? data.gabarito : "Não informado");
        }

        launchAnkiDroidIntent(activity, front, back);
    }

    private static String renderTemplate(String template, SemanticsSnapshot.QuestionData q) {
        if (template == null) {
            return "";
        }
        Map<String, String> vars = new LinkedHashMap<>();
        vars.put("id", nonNull(q.displayId));
        vars.put("materia", nonNull(q.materia));
        vars.put("assunto", nonNull(q.assunto));
        vars.put("banca", q.banca != null && !q.banca.isEmpty() ? q.banca : "QConcursos");
        vars.put("ano", nonNull(q.ano));
        vars.put("orgao", nonNull(q.orgao));
        vars.put("enunciado", nonNull(q.enunciado));
        vars.put("alternativas", nonNull(q.alternativasHtml));
        vars.put("alternativas_completas", nonNull(q.alternativasCompletas));
        vars.put("gabarito", nonNull(q.gabarito));
        vars.put("gabarito_texto", nonNull(q.gabaritoTexto));
        vars.put("url", nonNull(q.url));

        String out = template;
        for (Map.Entry<String, String> entry : vars.entrySet()) {
            out = replaceIgnoreCase(out, "{{" + entry.getKey() + "}}", entry.getValue());
        }
        // Clean empty <h4></h4> or empty gabarito-texto blocks when unavailable
        out = out.replace("<h4></h4>\n", "").replace("<h4></h4>", "");
        out = out.replace("<div class=\"gabarito-texto\"></div>\n", "")
                .replace("<div class=\"gabarito-texto\"></div>", "");
        return out.trim();
    }

    private static void launchAnkiDroidIntent(Activity activity, String front, String back) {
        String pkg = getAnkiPackage();
        Intent direct = new Intent(Intent.ACTION_SEND);
        direct.setType("text/plain");
        direct.putExtra(Intent.EXTRA_SUBJECT, front);
        direct.putExtra(Intent.EXTRA_TEXT, back);
        direct.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (pkg != null && !pkg.trim().isEmpty()) {
            direct.setPackage(pkg.trim());
        }

        try {
            activity.startActivity(direct);
            return;
        } catch (ActivityNotFoundException ignored) {
        } catch (Throwable t) {
            Toast.makeText(activity, "Erro ao abrir AnkiDroid: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            return;
        }

        // Fallback to chooser if user uses a parallel AnkiDroid build (e.g., com.ichi2.anki.A)
        Intent fallback = new Intent(Intent.ACTION_SEND);
        fallback.setType("text/plain");
        fallback.putExtra(Intent.EXTRA_SUBJECT, front);
        fallback.putExtra(Intent.EXTRA_TEXT, back);
        fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            activity.startActivity(Intent.createChooser(fallback, "Enviar questão ao AnkiDroid"));
        } catch (Throwable t) {
            Toast.makeText(activity, "AnkiDroid não encontrado no dispositivo.", Toast.LENGTH_LONG).show();
        }
    }

    private static String nonNull(String s) {
        return s != null ? s : "";
    }

    private static String replaceIgnoreCase(String source, String target, String replacement) {
        String lowerSrc = source.toLowerCase();
        String lowerTarget = target.toLowerCase();
        int idx = lowerSrc.indexOf(lowerTarget);
        if (idx < 0) {
            return source;
        }
        StringBuilder sb = new StringBuilder(source.length());
        int prev = 0;
        while (idx >= 0) {
            sb.append(source, prev, idx).append(replacement);
            prev = idx + target.length();
            idx = lowerSrc.indexOf(lowerTarget, prev);
        }
        sb.append(source, prev, source.length());
        return sb.toString();
    }
}
