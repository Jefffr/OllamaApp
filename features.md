# Features à implémenter

---

## 1. Résilience des chats en cours de génération

### Problème

Quand l'utilisateur quitte un chat pendant que l'IA génère une réponse, le ViewModel est détruit (NavBackStackEntry popé), la coroutine de streaming est cancellée, et la réponse partielle est perdue. Au retour sur le chat, aucune trace de la génération en cours — le chat semble figé.

### Solution retenue : Navigation par onglets (bottom navigation)

Chaque chat ouvert devient un onglet dans une bottom navigation. Les ViewModels sont scopés à chaque onglet et survivent tant que l'onglet existe. L'utilisateur peut switcher librement entre les chats sans interrompre les streams en cours.

**Composants :**

- **`ChatTabsState`** — état central qui gère la liste des onglets ouverts, l'onglet actif, et l'ajout/suppression de chats
- **`ChatScreen` avec support multi-instance** — chaque instance est liée à un `chatId`, conserve son ViewModel indépendant
- **`ChatTabBar`** — barre d'onglets horizontale affichant les titres des chats, avec pastille de stream en cours, bouton fermeture, et swipe pour fermer
- **`AppNavigation` refondue** — la bottom bar est persistante, les chats sont ouverts comme des onglets, pas comme des destinations de navigation empilées

**Comportement :**

| Action | Résultat |
|--------|----------|
| Ouverture d'un chat | Ajoute un onglet, lance la conversation |
| Switch vers un autre onglet | Le stream du chat précédent continue en arrière-plan |
| Retour sur un chat en cours de stream | L'UI reflète l'état actuel du stream (contenu, thinking, spinner) |
| Fermeture d'un onglet | Le ViewModel est détruit, le stream est cancellé proprement |
| Fin d'un stream en arrière-plan | La réponse est sauvegardée en base, notif envoyée (cf. feature 2) |

**Détail technique :** Conserver `ChatViewModel` tel quel (un par chat), mais le scoper à un `ViewModelStoreOwner` qui survit au switch d'onglet. Chaque onglet a son propre `NavBackStackEntry` ou `ViewModelStoreOwner` dédié.

---

## 2. Notifications de fin de génération

### 2a. Notification in-app (badge/bannière)

Quand un stream se termine sur un chat qui n'est **pas** l'onglet actif, une pastille apparaît sur l'onglet correspondant :

- **Pastille** : point vert sur l'onglet du chat
- **Bannière snackbar** (optionnelle) : "Réponse de [titre du chat] prête" avec un tap pour switcher vers l'onglet
- La pastille disparaît dès que l'utilisateur ouvre l'onglet

### 2b. Notification Android standard

Quand un stream se termine alors que l'app est en arrière-plan (ou que le chat n'est pas visible), une notification système est postée :

- **Titre** : "Réponse prête — [titre du chat]"
- **Texte** : début de la réponse (50 premiers caractères)
- **Tap** : ouvre l'app directement sur le bon chat (Deep Link `ollamaapp://chat/{chatId}`)
- **Chaîne de notification** : `chat_completed` (configurable dans les paramètres Android)
- **Regroupement** : plusieurs réponses → notifications groupées sous "OllamaApp"

**Implémentation :**

- **`ChatNotificationManager`** — gère les canaux, construit et poste les notifications via `NotificationCompat`
- **Deep Link** — la route `chat/{chatId}` doit accepter une URL entrante, le `MainActivity` parse l'intent et navigue vers le bon onglet
- **Permission** — `POST_NOTIFICATIONS` à demander au runtime (Android 13+)

---

---

## 3. Multi-langue (i18n)

### 3a. Traduction de l'interface (strings.xml)

Externaliser toutes les chaînes UI dans des ressources Android standard avec `strings.xml` par locale.

**Langues cibles :**
- Français (défaut)
- Anglais
- Espagnol
- Allemand
- (extensible via `values-xx/`)

**Fichiers :**
- `values/strings.xml` — français (langue par défaut de l'app)
- `values-en/strings.xml` — anglais
- `values-es/strings.xml` — espagnol
- `values-de/strings.xml` — allemand

**Chaînes à externaliser (liste non exhaustive) :**
- Titres d'écran, menus, boutons
- Placeholders, messages d'erreur
- Labels (token counter, thinking levels, agent status)
- Dialogues (suppression, création de chat)

### 3b. Prompt système adaptatif

Le prompt système doit s'adapter à la langue de l'utilisateur, avec deux modes au choix :

**Mode 1 — Forçage (recommandé par défaut) :** Le prompt système impose une langue de réponse.

```
You are a helpful, concise and precise AI assistant. You always answer in {language}.

Current date: {{date}}
Current time: {{time}}
...
```

**Mode 2 — Détection automatique :** Le prompt est dans la langue de l'utilisateur, le modèle répond naturellement dans cette langue.

**Paramètre SettingsDataStore :**
```kotlin
val APP_LANGUAGE = stringPreferencesKey("app_language")  // "system" | "fr" | "en" | "es" | "de"
```

### 3c. Détection de la langue utilisateur

- **Par défaut** : suivre `Locale.getDefault()` du système → `"system"`
- **Override manuel** : sélecteur de langue dans SettingsScreen (comme le thème)
- La langue sélectionnée détermine :
  - Les ressources UI chargées (`strings.xml`)
  - La langue cible dans le prompt système (mode forçage)
  - Le cas échéant, la langue du prompt système lui-même (mode détection)

### 3d. Prompt système par langue

Stocker un prompt par langue, ou utiliser un template unique avec variable `{language}` :

```kotlin
val DEFAULT_SYSTEM_PROMPT_EN = """
You are a helpful, concise and precise AI assistant. You always answer in English.

Current date: {{date}}
Current time: {{time}}

You have two tools available:
- web_search: to search for recent information...
- web_fetch: to read the content of a specific web page...

DO NOT use these tools if you are confident in your answer...

If despite searches you cannot find a reliable answer, say so clearly rather than making things up.
""".trimIndent()
```

La langue cible dans le prompt est injectée dynamiquement selon le paramètre `appLanguage` :
- `"system"` → détecter via `Locale.getDefault()` → `"français"` / `"English"` / etc.
- `"fr"` → `"français"`
- `"en"` → `"English"`
- etc.

**Implémentation :**
- **`AppStrings`** — objet central qui fournit les chaînes localisées pour le code Kotlin (hors Compose)
- **`LocalAppLanguage`** — `CompositionLocal` optionnel pour les chaînes dans le code Compose
- **`SettingsDataStore`** — +`appLanguage` (Flow + save)
- **`SettingsScreen`** — Card "Langue" avec RadioButtons (Système/Français/Anglais/Espagnol/Allemand)
- **`ChatViewModel.buildMessages()`** — injecte la langue dans le prompt système

## 4. Rendu des équations mathématiques (LaTeX)

### Problème

La librairie markdown actuelle (mikepenz multiplatform-markdown-renderer, basée sur intellij-markdown GFM) ne supporte pas les équations mathématiques. Les blocs `$$...$$` et inline `$...$` sont affichés comme du texte brut.

### Solution : Librairie + custom markdown component

**Librairie recommandée : [huarangmeng/latex](https://github.com/huarangmeng/latex)** (⭐ 73, active 2026, MIT)
- Compose-first : `Latex(latex = "x^2 + y^2 = 1")`
- Kotlin Multiplatform (Android/iOS/Desktop/Web)
- 372+ fonctions LaTeX : fractions, matrices, intégrales, chimie, accents, RTL, etc.
- Auto line-wrap, accessibilité MathSpeak, export PNG/JPEG/WEBP
- `io.github.huarangmeng:latex-renderer:1.3.0`

**Alternative : [RaTeX](https://github.com/erweixin/RaTeX)** (⭐ 526, Rust, KaTeX-compatible ~99%)
- Moteur Rust, très performant, pas de WebView
- Compose via canvas bas niveau
- `io.github.erweixin:ratex-android:0.0.16`

### Intégration avec le markdown existant

**Approche A — Composant markdown custom (plus propre) :**
- Créer un composant custom dans `markdownComponents` qui intercepte les blocs de code avec tag `math` ou `latex`
- Rendre avec `Latex()` au lieu de `MarkdownBasicText`

**Approche B — Pré-processing (plus simple) :**
- Avant de passer le contenu à `Markdown`, parser `$$...$$` et `$...$` avec une regex
- Remplacer par des placeholders dans le texte markdown
- Rendre chaque équation avec `Latex()` intercalée entre les blocs markdown

### Implémentation

- **`utils/LatexParser.kt`** — extrait les blocs `$$` et inline `$` du texte, retourne une liste de segments (texte normal / équation)
- **`ui/screens/ChatScreen.kt`** — modifier le rendu des messages pour utiliser `Latex()` sur les segments équation
- **`build.gradle.kts`** — ajouter `implementation("io.github.huarangmeng:latex-renderer:1.3.0")`

### Exemple de rendu

```kotlin
// Segment mixte : texte + équations
Column {
    Markdown(textSegments)  // texte normal
    Latex(latex = "\\frac{-b \\pm \\sqrt{b^2-4ac}}{2a}")  // équation display
    Markdown(moreText)  // suite du texte
}
```

---

## Ordre d'implémentation recommandé

1. Navigation par onglets (fondation)
2. Notif in-app (pastille + snackbar)
3. Notif Android + deep link
4. Multi-langue — 3a (strings.xml UI) puis 3b/3c/3d (prompt adaptatif + settings)
