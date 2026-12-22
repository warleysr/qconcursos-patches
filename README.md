# QConcursos Morphe Patches

Custom [Morphe](https://morphe.software) patches for QConcursos (`com.qconcursos.QCX`).

## Patches

### 1. Random unresolved question
- Adds a floating **`Aleatória`** button on the notebook question resolution screen (above the `< Anterior | Ir para questão | Próximo >` bar).
- **Zero additional HTTP requests:**
  - For **downloaded notebooks**, reads the app's own local SQLite database (`qc.db` — `notebook_questions`, `questions.resolved`, `questions_resolved_sync`) to pick a random unresolved question in the current notebook.
  - For **online notebooks**, uses the notebook's total question count from the UI (`01 de 71`) plus an in-session cache of resolved questions, automatically skipping any question already resolved on arrival.
- Automates navigation through the app's own **"Ir para questão"** dialog via Flutter's `AccessibilityBridge`.

### 2. Send question to AnkiDroid
- Adds a floating **`Anki`** button on the question resolution screen.
- Extracts the current question's metadata (`id`, `materia`, `ano`, `banca`, `orgao`, `enunciado`, `alternativas`, `gabarito`, `url`) from Flutter's live Semantics tree — and enriches it with full HTML / `Texto associado` / `assunto` / `gabarito` from `qc.db` when available (zero extra requests).
- Formats the card using the `tec-tools` HTML template (configurable via `frontTemplate`, `backTemplate`, and `ankiPackage` patch options).
- Opens **AnkiDroid** pre-filled via `Intent.ACTION_SEND` (`com.ichi2.anki`, `EXTRA_SUBJECT` = Front, `EXTRA_TEXT` = Back), with chooser fallback for parallel AnkiDroid builds.

## Supported Versions
- QConcursos `2.15.15` (`com.qconcursos.QCX`, minSdk 24)

## Using in Morphe Manager
Add this remote patch source URL in Morphe Manager:
```text
https://raw.githubusercontent.com/warleysr/qconcursos-patches/main/patches-bundle.json
```
Or download the latest `patches-*.mpp` directly from [Releases](https://github.com/warleysr/qconcursos-patches/releases/latest).
