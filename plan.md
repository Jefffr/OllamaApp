# Plan de corrections - OllamaApp

## Priorité 1 : Critique

### 🔲 1.1 - Protéger la clé API dans les logs ✅ Corrigé
- **Fichier** : `app/src/main/java/org/canalweb/ollamaapp/ui/viewmodels/ChatViewModel.kt`
- **Lignes** : 123-124
- **Action** : Remplacer `HttpLoggingInterceptor.Level.BODY` par `HttpLoggingInterceptor.Level.NONE` ou créer un interceptor custom qui masque `Authorization`.
- **Fichier** : `app/build.gradle.kts`
- **Action** : Ajouter une dépendance `debugImplementation` pour le logging interceptor (si BODY voulu en debug).

### 🔲 1.2 - Singleton Retrofit/OkHttpClient ✅ Corrigé
- **Fichier** : Créer `app/src/main/java/org/canalweb/ollamaapp/data/api/OllamaApiProvider.kt`
- **Action** : Extraire la création de Retrofit et OkHttpClient dans un singleton/object.
- **Fichiers impactés** :
  - `app/src/main/java/org/canalweb/ollamaapp/ui/viewmodels/ChatViewModel.kt:119-132` → utiliser le provider
  - `app/src/main/java/org/canalweb/ollamaapp/ui/viewmodels/ModelSelectionViewModel.kt:50-55` → utiliser le provider
  - `app/src/main/java/org/canalweb/ollamaapp/ui/viewmodels/SettingsViewModel.kt:67-72` → utiliser le provider

### 🔲 1.3 - Migrer le stockage DataStore → Room ✅ Corrigé
- **Fichier** : `app/src/main/java/org/canalweb/ollamaapp/data/database/ChatEntity.kt`
  - **Action** : Ajouter `@Entity(tableName = "chats")` et `@PrimaryKey(autoGenerate = true)`.
- **Fichier** : `app/src/main/java/org/canalweb/ollamaapp/data/database/ChatDao.kt`
  - **Action** : Implémenter le DAO (insert, getAll, delete, getById, getFlow).
- **Fichier** : `app/src/main/java/org/canalweb/ollamaapp/data/database/MessageDao.kt`
  - **Action** : Implémenter le DAO (insert, getByChatId, getFlow, deleteByChatId).
- **Fichier** : `app/src/main/java/org/canalweb/ollamaapp/data/database/AppDatabase.kt`
  - **Action** : Définir la base de données Room avec les entités et DAOs.
- **Fichier** : `app/build.gradle.kts`
  - **Action** : Ajouter le plugin KSP, ajouter les dépendances `room-compiler` et `room-ksp`.
- **Fichier** : `build.gradle.kts` (projet)
  - **Action** : Configurer le plugin KSP.
- **Fichier** : `gradle/libs.versions.toml`
  - **Action** : Ajouter les versions KSP.
- **Fichier** : `app/src/main/java/org/canalweb/ollamaapp/data/storage/ChatStorage.kt`
  - **Action** : Remplacer l'implémentation DataStore par Room. Conserver l'interface publique mais déléguer aux DAOs.

### 🔲 1.4 - Afficher le streaming en temps réel ✅ Corrigé
- **Fichier** : `app/src/main/java/org/canalweb/ollamaapp/ui/viewmodels/ChatViewModel.kt`
  - **Lignes** : 119-180 (méthode `streamResponse`)
  - **Action** : Ajouter un `_streamingContent = MutableStateFlow("")` et `_streamingThinking = MutableStateFlow("")`. Mettre à jour ces flows à chaque chunk reçu. Supprimer `_isStreaming` (redondant).
- **Fichier** : `app/src/main/java/org/canalweb/ollamaapp/ui/screens/ChatScreen.kt`
  - **Lignes** : 124-146 (bloc `isStreaming` dans LazyColumn)
  - **Action** : Remplacer le spinner "L'IA réfléchit..." par l'affichage en direct du contenu streamé (`streamingContent`).
  - **Ligne** : 38 (`isStreaming`)
  - **Action** : Remplacer par `streamingContent` et `streamingThinking`.

---

## Priorité 2 : Fonctionnel

### 🔲 2.1 - Réparer loadChat() (collectes concurrentes) ✅ Corrigé
- **Fichier** : `app/src/main/java/org/canalweb/ollamaapp/ui/viewmodels/ChatViewModel.kt`
- **Lignes** : 48-57
- **Action** : Ajouter un `Job` de collecte dans le ViewModel, l'annuler avant d'en relancer un nouveau via `collectJob?.cancel()`.

### 🔲 2.2 - Gestion d'erreur utilisateur ✅ Corrigé
- **Fichier** : `app/src/main/java/org/canalweb/ollamaapp/ui/viewmodels/ChatViewModel.kt`
- **Action** : Ajouter `_error = MutableStateFlow<String?>(null)`. Émettre les erreurs réseau/stream dans ce flow au lieu de `printStackTrace()`.
- **Fichier** : `app/src/main/java/org/canalweb/ollamaapp/ui/screens/ChatScreen.kt`
- **Action** : Afficher un Snackbar ou un bandeau d'erreur en cas de `error != null`. Ajouter un `SnackbarHostState`.

### 🔲 2.3 - Utiliser les routes Destinations au lieu de chaînes en dur ✅ Corrigé
- **Fichier** : `app/src/main/java/org/canalweb/ollamaapp/ui/screens/ChatListScreen.kt`
  - **Lignes** : 40 (`navController.navigate("modelSelection")`), 77 (`navController.navigate("chat/${chat.id}")`)
  - **Action** : Remplacer par `Destinations.ModelSelection.route` et `Destinations.Chat.createRoute(chat.id)`.
- **Fichier** : `app/src/main/java/org/canalweb/ollamaapp/ui/screens/ModelSelectionScreen.kt`
  - **Ligne** : 94 (`navController.navigate("chat/$chatId")`)
  - **Action** : Remplacer par `Destinations.Chat.createRoute(chatId)`.

---

## Priorité 3 : UI/UX

### 🔲 3.1 - Remplacer les emojis par des icônes Material Design ✅ Corrigé
- **Fichier** : `app/src/main/java/org/canalweb/ollamaapp/ui/screens/ChatScreen.kt`
  - **Lignes** : 85 (`"🔍"`), 86 (`"🔍̶"`), 91 (`"📄"`), 92 (`"📄̶"`)
  - **Action** : Remplacer par `Icons.Default.Search` / `Icons.Default.TravelExplore` avec toggle de couleur.
  - **Ligne** : 169 (`"📎 ${uri.lastPathSegment..."`), 273, 284
  - **Action** : Utiliser `Icon(Icons.Default.AttachFile, ...)` + texte.
- **Fichier** : `app/src/main/java/org/canalweb/ollamaapp/ui/screens/ChatListScreen.kt`
  - **Lignes** : 30 (`"🤖 Conversations"`), 33 (`"⚙️"`), 42 (`"➕"`), 58 (`"💬"`)
  - **Action** : `Icons.Default.Settings`, `Icons.Default.Add`, icône Material.
- **Fichier** : `app/src/main/java/org/canalweb/ollamaapp/ui/screens/ModelSelectionScreen.kt`
  - **Lignes** : 124 (`"🤖"`), 58 (`"❌ Erreur"`)
  - **Action** : `Icons.Default.SmartToy` ou icône Material.
- **Fichier** : `app/src/main/java/org/canalweb/ollamaapp/ui/screens/SettingsScreen.kt`
  - **Lignes** : 50 (`"←"`), 36 (`"✅ Connexion réussie!"`), 38 (`"❌ ${...}"`), 71 (`"🔐 Clé API"`), 110 (`"🧪 Tester la connexion"`), 127 (`"🧠 Afficher le thinking"`), 151 (`"ℹ️ Informations"`)
  - **Action** : `Icons.Default.ArrowBack`, icônes Material.

### 🔲 3.2 - Ajouter le rendu Markdown pour les réponses ✅ Corrigé
- **Fichier** : `app/build.gradle.kts`
  - **Action** : Vérifier que la dépendance markdown est ajoutée (elle est dans libs.versions.toml mais pas dans les dépendances).
- **Fichier** : `app/src/main/java/org/canalweb/ollamaapp/ui/screens/ChatScreen.kt`
  - **Ligne** : 293 (`Text(text = message.content)`)
  - **Action** : Remplacer par un composant `MarkdownText` utilisant la lib `multiplatform-markdown-renderer`.

### 🔲 3.3 - Limiter la taille des fichiers uploadés ✅ Corrigé
- **Fichier** : `app/src/main/java/org/canalweb/ollamaapp/utils/FileUtils.kt`
- **Lignes** : 12-23 (`uriToBase64`)
- **Action** : Ajouter une vérification de taille max (ex: 10 Mo) avant conversion, retourner un `Result<String>` au lieu de `String?`.

---

## Priorité 4 : Tests et finitions

### 🔲 4.1 - Ajouter des tests unitaires ✅ Corrigé
- **Fichier** : `app/src/test/java/org/canalweb/ollamaapp/ExampleUnitTest.kt`
- **Action** : Remplacer par de vrais tests (ChatViewModel, SettingsDataStore, FileUtils).

### 🔲 4.2 - Ajouter des tests UI ✅ Corrigé
- **Fichier** : `app/src/androidTest/java/org/canalweb/ollamaapp/ExampleInstrumentedTest.kt`
- **Action** : Ajouter des tests de navigation et d'affichage des écrans principaux.
