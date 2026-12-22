/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package app.morphe.patches.qconcursos.shared

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.fieldAccess
import com.android.tools.smali.dexlib2.Opcode

internal const val MAIN_ACTIVITY_CLASS = "Lcom/qconcursos/qcx/MainActivity;"
internal const val FLUTTER_JNI_CLASS = "Lio/flutter/embedding/engine/FlutterJNI;"
internal const val BRIDGE_EXTENSION_CLASS =
    "Lapp/morphe/extension/qconcursos/patches/QconcursosBridge;"
internal const val ANKI_EXPORTER_EXTENSION_CLASS =
    "Lapp/morphe/extension/qconcursos/patches/AnkiDroidExporter;"

internal object MainActivityOnCreateFingerprint : Fingerprint(
    definingClass = MAIN_ACTIVITY_CLASS,
    name = "onCreate",
    parameters = listOf("Landroid/os/Bundle;"),
    returnType = "V"
)

internal object MainActivityOnDestroyFingerprint : Fingerprint(
    definingClass = MAIN_ACTIVITY_CLASS,
    name = "onDestroy",
    parameters = listOf(),
    returnType = "V"
)

internal object FlutterJniAttachToNativeFingerprint : Fingerprint(
    definingClass = FLUTTER_JNI_CLASS,
    name = "attachToNative",
    parameters = listOf(),
    returnType = "V"
)

internal object FlutterJniSetSemanticsEnabledFingerprint : Fingerprint(
    definingClass = FLUTTER_JNI_CLASS,
    name = "setSemanticsEnabled",
    parameters = listOf("Z"),
    returnType = "V"
)

/**
 * Matches Flutter's AccessibilityBridge.updateSemantics(ByteBuffer, String[], ByteBuffer[]),
 * even when obfuscated by R8 (e.g. Lio/flutter/view/a;->p).
 */
internal object AccessibilityBridgeUpdateSemanticsFingerprint : Fingerprint(
    returnType = "V",
    parameters = listOf("Ljava/nio/ByteBuffer;", "[Ljava/lang/String;", "[Ljava/nio/ByteBuffer;"),
    custom = { _, classDef ->
        classDef.superclass == "Landroid/view/accessibility/AccessibilityNodeProvider;"
    }
)

/**
 * Matches Flutter's AccessibilityBridge.createAccessibilityNodeInfo(int) to resolve
 * the obfuscated flutterSemanticsTree HashMap field.
 */
internal object AccessibilityBridgeCreateNodeInfoFingerprint : Fingerprint(
    name = "createAccessibilityNodeInfo",
    parameters = listOf("I"),
    returnType = "Landroid/view/accessibility/AccessibilityNodeInfo;",
    filters = listOf(
        fieldAccess(
            opcode = Opcode.IGET_OBJECT,
            type = "Ljava/util/HashMap;"
        )
    ),
    custom = { _, classDef ->
        classDef.superclass == "Landroid/view/accessibility/AccessibilityNodeProvider;"
    }
)
