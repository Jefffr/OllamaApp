# OllamaApp - Configuration du projet

## Environnement

```bash
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
export ANDROID_HOME="$HOME/Library/Android/sdk"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$PATH"
```

- **JDK** : OpenJDK 21 (JBR embarqué par Android Studio)
- **SDK** : `~/Library/Android/sdk/`, platforms 35 + 36.1
- **Gradle** : 9.4.1
- **KSP** : 2.2.10-2.0.2 (pour Room)
- **Émulateur** : `Pixel_6a`

## Architecture

```
app/src/main/java/org/canalweb/ollamaapp/
├── MainActivity.kt              # Point d'entrée Compose
├── navigation/
│   └── AppNavigation.kt         # NavHost + Destinations (type-safe routes)
├── data/
│   ├── agent/
│   │   └── ResearchAgent.kt     # Agent de recherche (web_search + web_fetch programmatique)
│   ├── ModelDefaults.kt         # Contexte par défaut et support vision par modèle (prefix matching)
│   ├── api/
│   │   ├── OllamaApiService.kt  # Interface Retrofit (models, streaming, tool calling)
│   │   ├── OllamaApiProvider.kt # Singleton OkHttp/Retrofit (base: ollama.com/v1)
│   │   ├── OllamaToolApiProvider.kt # API outils (web_search, web_fetch)
│   │   └── RetryInterceptor.kt  # Retry auto avec backoff Fibonacci (429, 5xx, I/O)
│   ├── database/
│   │   ├── AppDatabase.kt       # Base Room v3 (singleton)
│   │   ├── ChatEntity.kt        # Entité Room "chats" (+contextSize)
│   │   ├── MessageEntity.kt     # Entité Room "messages"
│   │   ├── ModelEntity.kt       # Entité Room "models" (cache)
│   │   ├── ChatDao.kt           # DAO chats (CRUD + Flow)
│   │   ├── MessageDao.kt        # DAO messages (CRUD + Flow)
│   │   └── ModelDao.kt          # DAO models (CRUD + Flow, enabled DESC)
│   ├── storage/
│   │   └── ChatStorage.kt       # Facade Room (API publique stable)
│   └── store/
│       └── SettingsDataStore.kt # DataStore (clé API, thème, recherche, system prompt)
├── ui/
│   ├── theme/                   # Material3, dynamic colors, dark/light/system
│   ├── screens/
│   │   ├── ChatListScreen.kt    # Liste des conversations
│   │   ├── ChatScreen.kt        # Chat (streaming, markdown, bulles recherche)
│   │   ├── ModelSelectionScreen.kt # Sélection modèle (recherche, récents, dialogue contexte)
│   │   ├── ModelManagementScreen.kt # Gestion modèles (enable/disable, contexte, agent)
│   │   └── SettingsScreen.kt    # Paramètres (clé API, thème, recherche, thinking)
│   └── viewmodels/
│       ├── ChatListViewModel.kt
│       ├── ChatViewModel.kt     # Outils streaming, titrage auto, agent recherche
│       ├── ModelSelectionViewModel.kt
│       ├── ModelManagementViewModel.kt
│       └── SettingsViewModel.kt
└── utils/
    └── FileUtils.kt             # Base64, MIME, nom fichier, resize image, extraction texte PDF
```

## Commandes

```bash
# Compilation
./gradlew compileDebugKotlin

# Build complet
./gradlew assembleDebug

# Installer sur l'émulateur
~/Library/Android/sdk/platform-tools/adb install -r app/build/outputs/apk/debug/app-debug.apk

# Lancer l'app sur l'émulateur
~/Library/Android/sdk/platform-tools/adb shell am start -n org.canalweb.ollamaapp/.MainActivity

# Tests unitaires (18 tests)
./gradlew testDebugUnitTest

# Tests instrumentés (8 tests, nécessite émulateur)
./gradlew connectedAndroidTest

# Lancer l'émulateur
emulator -avd Pixel_6a
```

## Corrections appliquées (13/13)

| Priorité | # | Point | Statut |
|----------|---|-------|--------|
| P1 | 1.1 | Clé API dans les logs | ✅ |
| P1 | 1.2 | Singleton Retrofit/OkHttp | ✅ |
| P1 | 1.3 | Migration DataStore → Room | ✅ |
| P1 | 1.4 | Streaming temps réel | ✅ |
| P2 | 2.1 | Réparer loadChat() | ✅ |
| P2 | 2.2 | Gestion d'erreur utilisateur | ✅ |
| P2 | 2.3 | Routes Destinations | ✅ |
| P3 | 3.1 | Icônes Material Design | ✅ |
| P3 | 3.2 | Rendu Markdown | ✅ |
| P3 | 3.3 | Limite taille fichiers | ✅ |
| P4 | 4.1 | Tests unitaires | ✅ |
| P4 | 4.2 | Tests instrumentés | ✅ |

Détail complet dans `plan.md`.

## Améliorations UI/UX (sessions 2026-05-08 → 2026-05-10)

### Thème sombre manuel (2026-05-08)

- **SettingsDataStore** : +`THEME_MODE` (stringPreferencesKey, défaut "system"), +`themeMode` Flow, +`saveThemeMode()`
- **Theme.kt** : `OllamaAppTheme` lit `themeMode` depuis `SettingsDataStore`, applique `darkTheme = when (themeMode) { "dark" -> true, "light" -> false, else -> isSystemInDarkTheme() }`
- **SettingsScreen** : Card "Thème" avec 3 RadioButtons (Système/Clair/Sombre) dans un groupe `selectableGroup`
- **SettingsScreen scrollable** : `Modifier.verticalScroll(rememberScrollState())` car le contenu dépasse l'écran

### Sélection de modèle améliorée (2026-05-08)

- **Recherche** : `OutlinedTextField` avec icône Search pour filtrer les modèles par nom
- **Modèles récents** : `SettingsDataStore` stocke les 10 derniers modèles utilisés (JSON), triés par récence. `addRecentModel()` appelé à chaque création de chat
- **DisplayModels** : Modèles récents en premier, puis ordre alphabétique. Modèles désactivés en bas
- **Création de chat avec contexte** : AlertDialog avec champ `contextSize` au clic sur un modèle, par défaut la taille du modèle

### Cache des modèles dans Room (2026-05-08)

- **ModelEntity** : Nouvelle entité Room (`id`, `enabled`, `context_size` par défaut 32_000)
- **ModelDao** : `getAllModels()` (Flow, trié enabled DESC + id ASC), `getEnabledModels()` (Flow), insert/update/delete
- **AppDatabase** : Version 3, ajout table `models`
- **ModelSelectionViewModel** : Flag `synced` pour ne fetch l'API que si le cache est vide, utilise `modelDao.getEnabledModels()`
- **Default context size** : 32K pour tous les modèles (changé de 200K)
- **Default research model** : `gemma4:31b` (changé de "")

### Page gestion des modèles (2026-05-08)

- **ModelManagementScreen** : Nouvelle page accessible depuis Settings → "Gestion des modèles"
  - TopAppBar avec bouton Refresh (fetch API → préserve enabled/contextSize → upsert)
  - Sélecteur de modèle agent de recherche (ExposedDropdownMenuBox avec filtre)
  - Liste de cartes modèle avec :
    - Nom + étoile (Primary) si c'est le modèle agent
    - Contexte : ExposedDropdownMenuBox avec presets (32K/128K/200K/256K/1M) + saisie manuelle
    - Switch enable/disable
    - Modèle disable → va en bas de liste
- **ModelManagementViewModel** : `refreshModels()`, `toggleModel()`, `updateModelContextSize()`, `updateResearchModelId()`
- **Navigation** : Route `ModelManagement` ajoutée dans `AppNavigation`
- **SettingsScreen** : Suppression du sélecteur "Modèle agent de recherche" (doublon), ajout bouton "Gestion des modèles"

### Recherche web/fetch → Paramètres globaux (2026-05-08)

- **SettingsDataStore** : +`WEB_SEARCH_ENABLED` / `WEB_FETCH_ENABLED` (booleanPreferencesKey, défaut `true`)
- **SettingsScreen** : Card "Recherche web" avec deux Switch + texte explicatif
- **ChatScreen** : Suppression des IconButton Search/Description dans la TopAppBar

### Le modèle principal décide quand chercher — Architecture outils (2026-05-08)

**Refactoring majeur** : Le modèle principal reçoit les outils `web_search` et `web_fetch` et décide lui-même s'il en a besoin.

- **ChatViewModel** — `streamWithTools()` remplace l'ancien flux forcé :
  - Boucle max 3 tours avec `tools=[WEB_SEARCH_TOOL, WEB_FETCH_TOOL]` (ou vide si désactivé)
  - Parse les `tool_calls` depuis le stream SSE (accumulateur `ToolCallAccumulator`)
  - Si `assembledCalls.isEmpty()` → réponse directe, sauvegarde, titre
  - Si `assembledCalls.isNotEmpty()` → exécute `web_search` via `ResearchAgent` ou `web_fetch` via appel API direct
  - Les résultats sont injectés comme messages `role="tool"` pour le tour suivant
- **System prompt** : Injecté comme premier message quand des outils sont disponibles (`DEFAULT_SYSTEM_PROMPT` dans `SettingsDataStore`)
- **Delta.reasoning** : Ajouté dans `OllamaApiService.kt`. Certains modèles (deepseek) mettent leur sortie dans `reasoning` au lieu de `content`
- **Taille contexte** : Utilise `chat.contextSize` (spécifique à la conversation) au lieu du paramètre global

### Agent de recherche (ResearchAgent)

- **SearchGroup** : Regroupe un `web_search` et ses `web_fetch` associés
- **Exécution programmatique** : Extraction automatique de la première URL de chaque résultat search → `web_fetch` programmatique (le modèle ne rappelle pas toujours `web_fetch` après `web_search`)
- **Limite résultats** : `web_search` limité à 5 résultats
- **Status et tool calls UI** : Exposés via `_agentStatus` et `_agentToolCalls`, affichés dans le chat (cartes au-dessus de la réponse)

### Bulles de recherche dans le chat

- **Icône verte** : CheckCircle avec `Color(0xFF4CAF50)` sur les cartes d'outils terminées
- **Hiérarchie visuelle** : Les `web_fetch` sont indentés de 24dp sous leur `web_search` parent (`isNested`)
- **Positionnement** : Bulles de recherche au-dessus de la réponse IA (ordre : messages → agent_research → streaming)
- **Nettoyage** : `_agentToolCalls` vidé dans le `finally` de `streamWithTools()`

### Rendu Markdown

**Bibliothèque** : `com.mikepenz:multiplatform-markdown-renderer-m3:0.31.0`

- **Titres réduits** : `smallerHeadingsTypography()` — h1→headlineSmall, h2→titleLarge, h3→titleMedium, etc.
- **Liens** : `TextLinkStyles(style = SpanStyle(color = primary))`
- **Tableaux personnalisés** (`markdownTableComponents()`) : Largeurs calculées (40–280dp), scroll horizontal, texte multiligne

### Largeur des réponses IA

- **Messages IA / StreamingBubble** : `Modifier.fillMaxWidth()`
- **Messages utilisateur** : `Modifier.widthIn(max = 320.dp)`

### Génération automatique des titres (2026-05-10)

Après la première réponse de l'IA, un titre de 5 mots maximum est généré automatiquement.

- **Déclenchement** : `generateTitleIfNeeded(apiKey, aiResponse)` appelé dans `streamWithTools()` après `saveAIMessage()`, uniquement si le chat a encore le titre par défaut "Nouvelle conversation"
- **Implémentation** : Utilise `chatComplete()` (non-streaming) pour simplicité — pas de parsing SSE
- **Prompt** : Système = générateur de titres strict, 5 mots max, aucune phrase, suivi de `"Titre (5 mots max) :"` en message utilisateur
- **Piège corrigé** : Les modèles deepseek renvoient `content: ""` (chaîne vide ≠ null) et le vrai texte dans `reasoning`. Fallback : `content.ifBlank { null } ?: reasoning`
- **Limite** : Titre tronqué à 60 caractères via `take(60)`

### Corrections spécifiques deepseek-v4-flash

- **Champ `reasoning`** : Ajouté à `Delta` (streaming) et `ChatMessage` (non-streaming). deepseek met sa sortie dans `reasoning` au lieu de `content`
- **Streaming dans `streamWithTools`** : Capture `delta.reasoning` (pas seulement `delta.content`)
- **Titre non-streaming** : Capture `message?.reasoning` avec fallback si `content` est blank

### Fallback modèle de vision + describe_image (2026-05-10)

Les modèles sans capacité vision peuvent appeler un outil `describe_image` qui délègue à un modèle vision configuré.

- **SettingsDataStore** : +`VISION_MODEL_ID` (stringPreferencesKey, défaut `"gemma4:31b"`), +`visionModelId` Flow, +`saveVisionModelId()`
- **ChatViewModel** — `DESCRIBE_IMAGE_TOOL` : Définition de l'outil, nom `"describe_image"`, param `"query"` requis
  - `executeDescribeImage()` : Envoie l'image + query au modèle vision configuré, met à jour `_visionToolCall` pour l'UI
  - Ajouté à la liste d'outils uniquement si `isImage && !modelHasVision`
- **ModelManagementScreen** : Sélecteur "Fallback modèle de vision" (ExposedDropdownMenuBox avec filtre), étoile violette
- **ModelManagementViewModel** : `updateVisionModelId()`, collecte `settingsDataStore.visionModelId`
- **DEFAULT_SYSTEM_PROMPT** : Mis à jour pour mentionner l'outil `describe_image`

### Correction envoi d'images à l'API (2026-05-10)

**Bug critique** : Les images n'étaient jamais encodées en base64 ni envoyées à l'API. Les modèles vision répondaient "je ne vois pas d'image".

- **ChatMessage.content** : Changé de `String` à `Any` dans `OllamaApiService.kt` pour supporter le format multimodal OpenAI
- **Format multimodal** : `content` = liste de `{"type": "text", "text": "..."}` et `{"type": "image_url", "image_url": {"url": "data:image/webp;base64,..."}}`
- **Data URIs** : Construites dans `sendMessage()` quand `modelHasVision && isImage && fileBase64 != null`
- **Détection image** : Fallback par extension de fichier (`.webp`, `.heic`, etc.) en plus du MIME type
- **Impacts** : `ResearchAgent.extractFirstUrl()` cast `content as? String`, `generateTitleIfNeeded()` idem

### Carte d'analyse d'image avec miniature (2026-05-10)

Feedback visuel pendant l'analyse d'image par le modèle vision.

- **VisionToolState** : Data class avec `query: String`, `isComplete: Boolean`, `imageUri: String`
- **ChatViewModel** : `_visionToolCall: MutableStateFlow<VisionToolState?>`, `_pendingImageUri` pour l'URI de l'image
- **ChatScreen — VisionAnalysisCard** : Carte avec spinner/checkmark vert, texte "Analyse image", query, miniature AsyncImage 64dp
- **Nettoyage** : `_visionToolCall` et `_pendingImageUri` remis à null dans le `finally`

### Preview image dans les messages utilisateur (2026-05-10)

- **MessageBubble** : Remplacement du texte "Image: nomfichier" par `AsyncImage` avec `widthIn(max = 250.dp)`, `heightIn(max = 250.dp)`
- **Preview pièce jointe** : Miniature 72dp dans le champ de saisie quand une image est sélectionnée

### Capture photo + dialogue 3 choix (2026-05-12)

- **AndroidManifest** : +`CAMERA` permission, +`<uses-feature camera required="false">`, +`FileProvider` (authorities=`${applicationId}.fileprovider`)
- **res/xml/file_paths.xml** : `<cache-path name="camera_photos" path="." />`
- **ChatScreen** :
  - Dialogue `AlertDialog` avec 3 options : Appareil photo / Galerie / Fichiers
  - `cameraLauncher` (`ActivityResultContracts.TakePicture()`) → prend une photo → fichier temp dans `cacheDir`
  - `cameraPermissionLauncher` (`ActivityResultContracts.RequestPermission()`) → demande `CAMERA` au runtime
  - `launchCamera()` : crée `File.createTempFile("photo_", ".jpg")`, obtient URI via `FileProvider.getUriForFile()`
  - `filePicker.launch("image/*")` pour Galerie, `filePicker.launch("*/*")` pour Fichiers
- **Preview** : Le fichier sélectionné (image) affiche une miniature 72dp au lieu du nom

### Redimensionnement intelligent des images (2026-05-12)

- **FileUtils.resizeBitmapToMax()** : Si image > 1024x1024, scale down en gardant l'aspect ratio, compress JPEG qualité 85%
  - Utilise `BitmapFactory.Options.inJustDecodeBounds` pour lire les dimensions sans charger l'image
  - `Bitmap.createScaledBitmap()` + `bitmap.recycle()` pour libérer la mémoire
  - Si déjà ≤ maxDimension → retourne les bytes inchangés
- **ChatViewModel.sendMessage()** : Appelle `resizeBitmapToMax()` avant l'encodage base64 pour les images

### Extraction texte PDF et fichiers (2026-05-12)

- **pdfbox-android** : `com.tom-roush:pdfbox-android:2.0.27.0` ajouté aux dépendances
- **FileUtils.extractPdfText()** : `PDFBoxResourceLoader.init()` → `PDDocument.load(bytes)` → `PDFTextStripper.getText()` → limité à 8000 caractères
- **FileUtils.extractTextContent()** : Pour les fichiers texte (`.txt`, `.csv`, `.json`, `.md`, etc.), `String(bytes).take(8000)`
- **ChatViewModel.sendMessage()** : Extraction du contenu pour tous les fichiers non-image, passé comme `fileContent` à `buildMessages()`
- **buildMessages()** : Ajoute `[L'utilisateur a joint un fichier. Voici le contenu extrait :]` avant le texte extrait
- **MessageEntity.fileName** : Nouveau champ pour stocker le vrai nom du fichier (résolu via `ContentResolver.DISPLAY_NAME`), affiché dans la bulle

### Retry automatique avec backoff Fibonacci (2026-05-12)

- **RetryInterceptor** : Nouvel intercepteur OkHttp, max 9 retries, délais 1→2→3→5→8→13→21→34→55s
  - Retente sur erreurs serveur (429, 500, 502, 503, 504) et erreurs I/O
  - Appliqué aux deux clients OkHttp : `OllamaApiProvider` et `OllamaToolApiProvider`

### Navigation : retour liste des conversations (2026-05-12)

- **ModelSelectionScreen** : `navController.navigate(Chat) { popUpTo(ModelSelection) { inclusive = true } }` — le retour depuis un chat ramène à la liste, pas à la sélection modèle

### Recherche dans les conversations + date de création (2026-05-12)

- **ChatDao** : +`searchChatsFlow(query)` — requête SQLite `LIKE '%query%'` sur le titre, trié par date
- **ChatStorage** : +`searchChatsFlow(query)` — façade
- **ChatListViewModel** : `_searchQuery` StateFlow, `flatMapLatest` switch entre `getAllChatsFlow()` (vide) et `searchChatsFlow(query)` (recherche)
- **ChatListScreen** : `OutlinedTextField` avec icône Search, filtrage en temps réel
- **ChatItem** : Affichage de "Créé le dd/MM/yyyy HH:mm" via `SimpleDateFormat` sur `chat.createdAt`

## Corrections de sécurité et qualité (session 2026-05-12 → 2026-05-13)

Audit complet du code (36 fichiers), 20 corrections identifiées dans `corrections.md`. 12 appliquées.

### Sécurité des données utilisateur

- **1.1 allowBackup=false** : `AndroidManifest.xml` — désactive la sauvegarde automatique sur Google Drive (empêche la fuite de la clé API via backup cloud)
- **1.2 Clé API chiffrée** : `SettingsDataStore.kt` — migration de DataStore (texte brut) vers `EncryptedSharedPreferences` (AES256_GCM, Android Keystore TEE/StrongBox). L'API publique (`val apiKey: Flow<String>`) reste inchangée. Nécessite `androidx.security:security-crypto:1.1.0-alpha06`
- **1.3 Migrations Room explicites** : `AppDatabase.kt` — infrastructure `ALL_MIGRATIONS` avec schéma v6 documenté, template `MIGRATION_6_7` prêt. `fallbackToDestructiveMigration(true)` conservé en dernier recours
- **1.4 Logger conditionnel** : `utils/Logger.kt` — wrapper `android.util.Log` avec garde `BuildConfig.DEBUG` sur `d()` et `w()`. `e()` toujours loggué. 10 appels remplacés dans `ChatViewModel`, `ResearchAgent`, `RetryInterceptor`. `buildConfig = true` activé dans `buildFeatures`

### Sécurité des prompts IA

- **2.1 Sanitizer system prompt** : `ChatViewModel.sanitizeSystemPrompt()` — bloque 13 patterns d'injection (`[END OF SYSTEM PROMPT]`, `<|im_start|>`, `ignore previous instructions`, etc.), remplacés par `[BLOQUÉ]`. Limite 4000 caractères. Appliqué dans `buildMessages()` avant envoi API
- **2.2 SSRF web_fetch — UrlValidator** : `utils/UrlValidator.kt` — `isUrlSafe()` bloque schémas non-HTTP, localhost, IPv4 privées (10.x, 172.16-31.x, 192.168.x, 127.x, 169.254.x, 0.0.0.0), IPv6 locales (::1, fe80, fc00/fd00). Appliqué en double défense : `ResearchAgent.executeToolCall()` et `ChatViewModel.executeWebFetch()`
- **2.4 Prompt agent de recherche durci** : `ResearchAgent.SYSTEM_PROMPT` — section SÉCURITÉ ajoutée (bloque IPs privées et protocoles non-HTTP), sans censure de contenu
- **2.5 Toggle génération des titres** : `SettingsScreen` — carte "Génération des titres" avec Switch (activé par défaut) sous la carte Recherche web. `ChatViewModel` vérifie `autoTitleEnabled.first()` avant `generateTitleIfNeeded()`

### Qualité du code

- **3.3 catch(Exception) silencieux** : 10+ blocs `catch (_: Exception) {}` remplacés par `Logger.w()`/`Logger.e()` avec contexte dans `ChatViewModel`, `ResearchAgent`, `FileUtils`
- **3.4 StringBuilder streaming** : `fullContent +=` et `fullThinking +=` remplacés par `StringBuilder.append()` dans les boucles SSE de `ChatViewModel` et `ResearchAgent`. Évite O(n²) allocations mémoire
- **3.5 Fichiers streamés** : `FileUtils.extractPdfText()` utilise `PDDocument.load(stream)` au lieu de `readBytes()`. `extractTextContent()` lit via `BufferedReader.read(CharArray)` limité à 8000 chars. `pdfBoxInitialized` protégé par double-checked locking
- **3.6 !! remplacés** : 5 `result.body()!!` → `result.body()?.` + fallback (`?: ""`, `?: emptyList()`) dans `ChatViewModel` et `ResearchAgent`
- **3.8 Gson partagé** : `ChatScreen.kt` — instance `gson` extraite en `private val` au niveau fichier, plus de `Gson()` dans des `remember`
- **3.9 Titre par défaut constant** : `ChatEntity.DEFAULT_TITLE` dans le companion object, référencé depuis `ModelSelectionViewModel` et `ChatViewModel`

### Architecture mise à jour

```
app/src/main/java/org/canalweb/ollamaapp/
├── ...
├── data/
│   ├── ...
│   ├── store/
│   │   └── SettingsDataStore.kt # EncryptedSharedPreferences pour API key + DataStore pour le reste
│   ...
├── utils/
│   ├── FileUtils.kt             # Base64, MIME, nom, resize, extraction PDF (streamée), texte
│   ├── Logger.kt                # Wrapper Log avec BuildConfig.DEBUG
│   └── UrlValidator.kt          # Validation URLs (anti-SSRF, bloque IPs privées)
```
