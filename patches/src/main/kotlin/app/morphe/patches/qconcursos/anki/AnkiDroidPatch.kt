/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package app.morphe.patches.qconcursos.anki

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.stringOption
import app.morphe.patches.qconcursos.shared.ANKI_EXPORTER_EXTENSION_CLASS
import app.morphe.patches.qconcursos.shared.BRIDGE_EXTENSION_CLASS
import app.morphe.patches.qconcursos.shared.Constants.COMPATIBILITY_QCONCURSOS
import app.morphe.patches.qconcursos.shared.flutterSemanticsHookPatch
import app.morphe.util.returnEarly

private const val DEFAULT_ANKI_PACKAGE = "com.ichi2.anki"

private const val DEFAULT_FRONT_TEMPLATE =
    "<h3>{{materia}}</h3>\n" +
        "<h4>{{assunto}}</h4>\n" +
        "<p><strong>Questão:</strong> {{id}} ({{banca}} / {{ano}} - {{orgao}})</p>\n" +
        "<div class=\"enunciado\">{{enunciado}}</div>\n" +
        "<hr>\n" +
        "<div class=\"alternativas\">{{alternativas}}</div>"

private const val DEFAULT_BACK_TEMPLATE =
    "<h3>Gabarito: {{gabarito}}</h3>\n" +
        "<div class=\"gabarito-texto\">{{gabarito_texto}}</div>\n" +
        "<hr>\n" +
        "<p><small><a href=\"{{url}}\">Ver no QConcursos</a></small></p>"

@Suppress("unused")
val ankiDroidPatch = bytecodePatch(
    name = "Send question to AnkiDroid",
    description = "Adds a button on the question resolution screen to export the current question to AnkiDroid using Android Intents (tec-tools style)."
) {
    compatibleWith(COMPATIBILITY_QCONCURSOS)

    dependsOn(flutterSemanticsHookPatch)

    val ankiPackage by stringOption(
        key = "ankiPackage",
        default = DEFAULT_ANKI_PACKAGE,
        title = "AnkiDroid package name",
        description = "Target Android package for AnkiDroid intents (e.g. com.ichi2.anki or com.ichi2.anki.A).",
        required = false
    )

    val frontTemplate by stringOption(
        key = "frontTemplate",
        default = DEFAULT_FRONT_TEMPLATE,
        title = "Card front HTML template",
        description = "HTML template for the card front. Supports {{id}}, {{materia}}, {{assunto}}, {{banca}}, {{ano}}, {{orgao}}, {{enunciado}}, {{alternativas}}, {{url}}.",
        required = false
    )

    val backTemplate by stringOption(
        key = "backTemplate",
        default = DEFAULT_BACK_TEMPLATE,
        title = "Card back HTML template",
        description = "HTML template for the card back. Supports {{gabarito}}, {{gabarito_texto}}, {{url}}, {{id}}, {{materia}}.",
        required = false
    )

    execute {
        Fingerprint(
            definingClass = BRIDGE_EXTENSION_CLASS,
            name = "isAnkiButtonEnabled",
            returnType = "Z"
        ).method.returnEarly(true)

        val configuredPkg = ankiPackage?.trim().orEmpty()
        if (configuredPkg.isNotEmpty() && configuredPkg != DEFAULT_ANKI_PACKAGE) {
            Fingerprint(
                definingClass = ANKI_EXPORTER_EXTENSION_CLASS,
                name = "getAnkiPackage",
                returnType = "Ljava/lang/String;"
            ).method.addInstructions(
                0,
                """
                    const-string v0, "${escapeSmaliString(configuredPkg)}"
                    return-object v0
                """
            )
        }

        val configuredFront = frontTemplate?.trim().orEmpty()
        if (configuredFront.isNotEmpty() && configuredFront != DEFAULT_FRONT_TEMPLATE) {
            Fingerprint(
                definingClass = ANKI_EXPORTER_EXTENSION_CLASS,
                name = "getFrontTemplate",
                returnType = "Ljava/lang/String;"
            ).method.addInstructions(
                0,
                """
                    const-string v0, "${escapeSmaliString(configuredFront)}"
                    return-object v0
                """
            )
        }

        val configuredBack = backTemplate?.trim().orEmpty()
        if (configuredBack.isNotEmpty() && configuredBack != DEFAULT_BACK_TEMPLATE) {
            Fingerprint(
                definingClass = ANKI_EXPORTER_EXTENSION_CLASS,
                name = "getBackTemplate",
                returnType = "Ljava/lang/String;"
            ).method.addInstructions(
                0,
                """
                    const-string v0, "${escapeSmaliString(configuredBack)}"
                    return-object v0
                """
            )
        }
    }
}

private fun escapeSmaliString(value: String): String = value
    .replace("\\", "\\\\")
    .replace("\"", "\\\"")
    .replace("\n", "\\n")
    .replace("\r", "\\r")
    .replace("\t", "\\t")
