# Corrections - Audit de sécurité et qualité

Projet open-source distribué sur GitHub. Les corrections priorisent la protection
des données utilisateur, la sécurité des prompts, et la qualité du code pour les
contributeurs. L'obfuscation du code n'est pas pertinente (code public).

---

## 1. Sécurité des données utilisateur

### 1.1 Sauvegarde automatique de la clé API sur Google Drive ✅ CORRIGÉ

| | |
|---|---|
| **Fichier** | `app/src/main/AndroidManifest.xml:12` |
| **Sévérité** | Critique |
| **Statut** | **Corrigé 2026-05-12** : `android:allowBackup="false"` |

---

### 1.2 Clé API stockée en clair dans DataStore ✅ CORRIGÉ

| | |
|---|---|
| **Fichier** | `SettingsDataStore.kt` |
| **Sévérité** | Critique |
| **Statut** | **Corrigé 2026-05-12** : API key migrée vers `EncryptedSharedPreferences` (AES256_GCM + Keystore). `MasterKey` utilise le hardware sécurisé (TEE/StrongBox). Flow conservé via `MutableStateFlow` pour compatibilité. |
| **Détail** | Ajout de `androidx.security:security-crypto:1.1.0-alpha06`, suppression de `API_KEY` DataStore key, ajout de `_apiKey` MutableStateFlow initialisé depuis `EncryptedSharedPreferences` |

---

### 1.3 fallbackToDestructiveMigration supprime les données sans avertissement ✅ CORRIGÉ

| | |
|---|---|
| **Fichier** | `AppDatabase.kt` |
| **Sévérité** | Moyenne |
| **Statut** | **Corrigé 2026-05-12** : Infrastructure de migrations en place. Schéma v6 documenté. `ALL_MIGRATIONS` array pour les migrations futures. Template `MIGRATION_6_7` prêt à l'emploi. `fallbackToDestructiveMigration(true)` conservé en filet de sécurité dernier recours. |

---

### 1.4 Logs de debug exposés en release ✅ CORRIGÉ

| | |
|---|---|
| **Fichiers** | `utils/Logger.kt` (nouveau), `ChatViewModel.kt`, `ResearchAgent.kt`, `RetryInterceptor.kt` |
| **Sévérité** | Haute |
| **Statut** | **Corrigé 2026-05-12** : `Logger.kt` créé avec garde `BuildConfig.DEBUG` sur `d()` et `w()`. `e()` toujours loggué. 10 appels remplacés (6 `Log.d` + 2 `Log.w` → `Logger.d`/`Logger.w`). `buildConfig = true` activé dans buildFeatures. |

---

### 1.5 Pas de certificate pinning ❌ REFUSÉ

| | |
|---|---|
| **Fichier** | Aucun (manquant : `res/xml/network_security_config.xml`) |
| **Sévérité** | Haute |
| **Statut** | **Refusé 2026-05-13** : Maintenance trop lourde (rotation des certificats). Android force déjà HTTPS par défaut. Risque MITM accepté pour le contexte open source. |

**Correction :** Créer `app/src/main/res/xml/network_security_config.xml` :

```xml
<?xml version="1.0" encoding="utf-8"?>
<network-security-config>
    <domain-config cleartextTrafficPermitted="false">
        <domain includeSubdomains="true">ollama.com</domain>
        <pin-set expiration="2027-01-01">
            <pin digest="SHA-256">TODO: vrai hash du certificat ollama.com</pin>
            <pin digest="SHA-256">TODO: backup pin</pin>
        </pin-set>
    </domain-config>
</network-security-config>
```

Ajouter dans `AndroidManifest.xml` :
```xml
<application
    android:networkSecurityConfig="@xml/network_security_config"
    ...
```

**Note :** Les hashs de certificat doivent être extraits du vrai certificat ollama.com. Si on ne les a pas, on peut au minimum mettre le fichier avec `cleartextTrafficPermitted="false"` pour forcer HTTPS.

---

## 2. Sécurité des prompts IA

### 2.1 System prompt utilisateur sans validation ✅ CORRIGÉ

| | |
|---|---|
| **Fichier** | `ChatViewModel.kt` |
| **Sévérité** | Critique |
| **Statut** | **Corrigé 2026-05-12** : `sanitizeSystemPrompt()` bloque 13 patterns d'injection (délimiteurs, `ignore previous instructions`, etc.), remplacés par `[BLOQUÉ]`. Limite de 4000 caractères. Appliqué dans `buildMessages()` avant envoi API. |

---

### 2.2 SSRF via web_fetch — pas de validation d'URL ✅ CORRIGÉ

| | |
|---|---|
| **Fichier** | `utils/UrlValidator.kt` (nouveau), `ResearchAgent.kt`, `ChatViewModel.kt` |
| **Sévérité** | Critique |
| **Statut** | **Corrigé 2026-05-12** : `UrlValidator.isUrlSafe()` créé. Bloque : schémas non-HTTP, localhost, IPv4 privées (10.x, 172.16-31.x, 192.168.x, 127.x, 169.254.x, 0.0.0.0), IPv6 locales (::1, fe80, fc00/fd00). Appliqué en double couche : dans `ResearchAgent.executeToolCall()` ET `ChatViewModel.executeWebFetch()`. |

---

### 2.3 Agent de recherche : `tool_choice: "required"` forcé ❌ NON APPLICABLE

| | |
|---|---|
| **Fichier** | `ResearchAgent.kt:117` |
| **Sévérité** | - |
| **Statut** | **Non applicable** : L'agent de recherche est appelé uniquement après que le modèle principal a décidé qu'une recherche est nécessaire. `tool_choice: "required"` est le comportement voulu — l'agent doit chercher, pas répondre sans outils. |

---

### 2.4 Prompt agent de recherche non durci ✅ CORRIGÉ

| | |
|---|---|
| **Fichier** | `ResearchAgent.kt:58-67` |
| **Sévérité** | Haute |
| **Statut** | **Corrigé 2026-05-12** : Section SÉCURITÉ ajoutée au prompt de l'agent. Bloque les IPs privées (192.168.x.x, 10.x.x.x, 127.x.x.x, localhost, 169.254.x.x) et les protocoles non-HTTP (file://, ftp://). Sans censure de contenu — uniquement protection réseau. |

---

### 2.5 Génération automatique des titres sans consentement ✅ CORRIGÉ

| | |
|---|---|
| **Fichiers** | `SettingsDataStore.kt`, `SettingsViewModel.kt`, `SettingsScreen.kt`, `ChatViewModel.kt` |
| **Sévérité** | Moyenne |
| **Statut** | **Corrigé 2026-05-13** : Toggle "Activer la génération automatique" ajouté dans Paramètres → carte "Génération des titres" sous Recherche web. Activé par défaut. `ChatViewModel` vérifie `autoTitleEnabled.first()` avant d'appeler `generateTitleIfNeeded()`. |

---

### 2.6 Markdown IA rendu sans filtrage des liens

| | |
|---|---|
| **Fichier** | `ChatScreen.kt:627-631,696-701` |
| **Sévérité** | Moyenne |
| **Risque** | L'IA peut générer des liens de phishing ou malveillants qui sont cliquables directement. |

**Correction :** Voir si la lib markdown supporte un callback `onLinkClick` pour intercepter et afficher une confirmation. Sinon, configurer `TextLinkStyles` pour désactiver l'ouverture automatique :

```kotlin
// Dans ChatScreen.kt, configurer le Markdown avec un handler de lien
Markdown(
    content = content,
    ...
    // La lib mikepenz supporte un annotator pour intercepter les liens
)
```

À défaut, au minimum logger les URLs rendues pour que l'utilisateur ait un warning visuel (style différent sur les liens externes).

---

### 2.7 describe_image : pas de clause vie privée

| | |
|---|---|
| **Fichier** | `ChatViewModel.kt:544` |
| **Sévérité** | Basse |
| **Risque** | Le modèle vision peut décrire des informations personnelles dans les photos. |

**Correction :**
```kotlin
val systemPrompt = "Decris precisement le contenu de l'image fournie. " +
    "Ne decris pas les informations personnelles identifiables " +
    "(visages, plaques, adresses, numeros de telephone) qui pourraient apparaitre."
```

---

## 3. Qualité du code

### 3.1 ChatViewModel : God Class de 688 lignes

| | |
|---|---|
| **Fichier** | `ChatViewModel.kt` (fichier entier) |
| **Sévérité** | Critique |
| **Risque** | 8 responsabilités dans une classe. Impossible à tester, modifications risquées, onboarding difficile pour les contributeurs. |

**Responsabilités à séparer :**

| Responsabilité | Nouvelle classe |
|---|---|
| Parsing SSE + accumulation tool calls | `SseStreamParser.kt` |
| Exécution des outils (research, web_fetch, describe_image) | `ToolExecutionEngine.kt` |
| Génération de titre | `TitleGenerator.kt` |
| Construction des messages pour l'API | `MessageBuilder.kt` |
| Gestion du chat (load/save/delete messages) | `ChatSessionManager.kt` |
| Streaming + state management | Resterait dans `ChatViewModel.kt` (allégé) |

**Architecture cible :**
```
ChatViewModel
  └─ ChatSessionManager (load/save messages, chat lifecycle)
  └─ MessageBuilder (buildMessages, sanitizeSystemPrompt)
  └─ ToolExecutionEngine
       └─ ResearchAgent (existant, à alléger)
       └─ ImageDescriber (extrait de describe_image)
       └─ WebFetcher (extrait de web_fetch direct)
  └─ TitleGenerator (generateTitleIfNeeded)
  └─ SseStreamParser (parsing partagé avec ResearchAgent)
```

---

### 3.2 Parsing SSE dupliqué (copier-coller)

| | |
|---|---|
| **Fichiers** | `ResearchAgent.kt:136-161` et `ChatViewModel.kt:380-414` |
| **Sévérité** | Critique |
| **Risque** | Deux implémentations du même parsing. Un bugfix dans l'une ne sera pas appliqué dans l'autre. `ToolCallAccumulator` défini deux fois (`ResearchAgent.kt:362-373` et `ChatViewModel.kt:660-671`). |

**Correction :** Créer `data/api/SseStreamParser.kt` :

```kotlin
data class ParsedChunk(
    val content: String?,
    val reasoningContent: String?,
    val toolCalls: List<DeltaToolCall>?
)

data class AssembledToolCall(
    val id: String,
    val functionName: String,
    val arguments: String
)

class SseStreamParser {
    private val gson = Gson()

    fun parseLine(line: String): ParsedChunk? {
        if (!line.startsWith("data: ")) return null
        val json = line.removePrefix("data: ").trim()
        if (json == "[DONE]") return null
        return try {
            val chunk = gson.fromJson(json, StreamChunk::class.java)
            ParsedChunk(
                content = chunk.choices?.firstOrNull()?.delta?.content,
                reasoningContent = chunk.choices?.firstOrNull()?.delta?.reasoning_content,
                toolCalls = chunk.choices?.firstOrNull()?.delta?.tool_calls
            )
        } catch (_: Exception) {
            ParsedChunk(null, null, null)
        }
    }

    fun accumulateToolCalls(chunks: List<ParsedChunk>): List<AssembledToolCall> {
        val byIndex = mutableMapOf<Int, StringBuilder>()
        val byId = mutableMapOf<Int, String>()
        val byName = mutableMapOf<Int, String>()

        for (chunk in chunks) {
            for (tc in chunk.toolCalls ?: continue) {
                val idx = tc.index ?: continue
                if (tc.id != null) byId[idx] = tc.id
                if (tc.function?.name != null) byName[idx] = tc.function.name
                val args = tc.function?.arguments ?: continue
                byIndex.getOrPut(idx) { StringBuilder() }.append(args)
            }
        }

        return byIndex.map { (idx, args) ->
            AssembledToolCall(
                id = byId[idx] ?: "",
                functionName = byName[idx] ?: "",
                arguments = args.toString()
            )
        }
    }
}
```

Utiliser cette classe dans `ChatViewModel` ET `ResearchAgent`.

---

### 3.3 catch(Exception) silencieux ✅ CORRIGÉ

| | |
|---|---|
| **Fichiers** | `ChatViewModel.kt`, `ResearchAgent.kt`, `FileUtils.kt` |
| **Sévérité** | Haute |
| **Statut** | **Corrigé 2026-05-13** : 10+ catch blocks remplacés par `Logger.w`/`Logger.e` avec contexte. Parsing SSE loggue les erreurs JSON (une par chunk corrompu). Erreurs I/O et PDF remontées. |

---

### 3.4 Concaténation de strings en O(n²) dans le streaming ✅ CORRIGÉ

| | |
|---|---|
| **Fichiers** | `ResearchAgent.kt`, `ChatViewModel.kt` |
| **Sévérité** | Haute |
| **Statut** | **Corrigé 2026-05-12** : `fullContent +=` et `fullThinking +=` remplacés par `StringBuilder.append()` dans les deux boucles de streaming. `toString()` final après la boucle. Évite des milliers de realocations mémoire par réponse streamée. |

---

### 3.5 Fichiers entiers chargés en mémoire ✅ CORRIGÉ

| | |
|---|---|
| **Fichier** | `FileUtils.kt` |
| **Sévérité** | Haute |
| **Statut** | **Corrigé 2026-05-13** : `extractPdfText` utilise `PDDocument.load(stream)` au lieu de charger les bytes en RAM. `extractTextContent` lit via `BufferedReader.read(CharArray)` limité à 8000 chars. `pdfBoxInitialized` protégé par double-checked locking. `getFileName` n'utilise plus `!!`. |

---

### 3.6 !! (non-null assertion) fragile ✅ CORRIGÉ

| | |
|---|---|
| **Fichiers** | `ChatViewModel.kt`, `ResearchAgent.kt` |
| **Sévérité** | Moyenne |
| **Statut** | **Corrigé 2026-05-13** : 5 `!!` sur `body()` remplacés par `?.` + fallback (`?: ""`, `?: emptyList()`). Plus de risque de crash si la null-check est modifiée. |

---

### 3.7 Thread.sleep() dans RetryInterceptor bloque le pool OkHttp ✅ CORRIGÉ

| | |
|---|---|
| **Fichier** | `RetryInterceptor.kt` (supprimé), `RetryUtil.kt` (nouveau) |
| **Sévérité** | Moyenne |
| **Statut** | **Corrigé 2026-05-13** : `RetryInterceptor.kt` supprimé. `RetryUtil.kt` créé avec `withRetry()` suspend function utilisant `delay()` coroutine au lieu de `Thread.sleep()`. 11 appels API wrappés dans `ChatViewModel`, `ResearchAgent`, `ModelSelectionViewModel`, `ModelManagementViewModel`, `SettingsViewModel`. Les threads OkHttp ne sont plus bloqués pendant les délais de retry. |

**Correction appliquée :** `RetryUtil.withRetry {}` enveloppe chaque appel Retrofit. Délais Fibonacci (1s→55s), max 9 retries sur codes 429/5xx et IOException. `delay()` libère le thread coroutine au lieu de bloquer un thread du pool OkHttp.

---

### 3.8 Instance Gson créée dans un Composable ✅ CORRIGÉ

| | |
|---|---|
| **Fichier** | `ChatScreen.kt` |
| **Sévérité** | Basse |
| **Statut** | **Corrigé 2026-05-13** : Instance `gson` extraite en `private val` au niveau fichier. Plus de `Gson()` dans des `remember`. |

---

### 3.9 Titre par défaut en dur à deux endroits ✅ CORRIGÉ

| | |
|---|---|
| **Fichiers** | `ChatEntity.kt`, `ModelSelectionViewModel.kt`, `ChatViewModel.kt` |
| **Sévérité** | Basse |
| **Statut** | **Corrigé 2026-05-13** : `ChatEntity.DEFAULT_TITLE` définie dans le companion object. Les 2 occurrences hardcodées remplacées par la constante. |

---

### 3.10 Pas d'internationalisation (strings en dur)

| | |
|---|---|
| **Fichiers** | Tous les fichiers UI |
| **Sévérité** | Basse |
| **Risque** | Impossible à traduire sans refactor complet. Problème pour un projet open-source qui veut des contributeurs internationaux. |

**Correction :** Extraire toutes les strings dans `res/values/strings.xml` :

```xml
<resources>
    <string name="app_name">OllamaApp</string>
    <string name="conversations">Conversations</string>
    <string name="new_conversation">Nouvelle conversation</string>
    <string name="search_conversation">Rechercher une conversation...</string>
    <string name="no_conversations">Aucune conversation</string>
    <string name="start_new_chat">Commencez une nouvelle conversation!</string>
    <string name="no_results">Aucun résultat</string>
    <string name="try_other_keywords">Essayez avec d\'autres mots-clés.</string>
    <string name="delete_conversation_title">Supprimer la conversation ?</string>
    <string name="delete_irreversible">Cette action est irréversible.</string>
    <string name="delete">Supprimer</string>
    <string name="cancel">Annuler</string>
    <string name="settings">Paramètres</string>
    <string name="model">Modèle</string>
    <string name="created_at">Créé le</string>
    <string name="ai_writing">L\'IA écrit...</string>
    <string name="searching">Recherche en cours...</string>
    <string name="search_error">Erreur recherche</string>
    <string name="select_model">Sélectionner un modèle</string>
    <string name="attach_file">Joindre un fichier</string>
    <string name="camera">Appareil photo</string>
    <string name="gallery">Galerie</string>
    <string name="files">Fichiers</string>
    <string name="remove">Retirer</string>
    <string name="analyzing_image">Analyse image...</string>
    <string name="image_analyzed">Image analysée</string>
    <!-- etc -->
</resources>
```

Utiliser `stringResource(R.string.xxx)` dans les Composable.

---

## 4. Résumé — Ordre de correction recommandé

| Étape | Correction | Impact | Effort |
|-------|-----------|--------|--------|
| 1 | Désactiver `allowBackup` | Sécurité critique | 1 ligne |
| 2 | Chiffrer la clé API (EncryptedSharedPreferences) | Sécurité critique | ~30 lignes |
| 3 | Validation des URLs avant web_fetch | Sécurité critique | ~30 lignes |
| 4 | Remplacer `Log.d` par Logger conditionnel | Sécurité haute | ~15 lignes + replace all |
| 5 | Durcir le prompt de l'agent de recherche | Prompt haute | ~15 lignes |
| 6 | Sanitizer le system prompt utilisateur | Prompt critique | ~25 lignes |
| 7 | Remplacer concatenation par StringBuilder | Perf haute | ~10 lignes × 2 |
| 8 | Streamer les fichiers au lieu de tout charger en RAM | Perf haute | ~20 lignes |
| 9 | Remplacer catch(Exception){} silencieux | Qualité haute | ~20 lignes |
| 10 | `tool_choice: "auto"` au lieu de `"required"` | Prompt haute | 1 ligne |
| 11 | Créer `SseStreamParser` partagé | Qualité critique | ~80 lignes |
| 12 | Extraire strings dans `strings.xml` | Qualité basse | ~100 lignes |
| 13 | Remplacer `!!` par `?.` + fallback | Qualité moyenne | ~5 lignes |
| 14 | `ChatEntity.DEFAULT_TITLE` constant | Qualité basse | ~5 lignes |
| 15 | Splitter `ChatViewModel` en classes spécialisées | Qualité critique | ~400 lignes |
| 16 | Remplacer `Thread.sleep()` par `delay()` coroutine | Qualité moyenne | ~40 lignes |
| 17 | Toggle génération auto des titres | Prompt moyenne | ~30 lignes |
| 18 | Ajouter `network_security_config.xml` | Sécurité haute | ~20 lignes |
| 19 | Remplacer `fallbackToDestructiveMigration` par des `Migration` | Sécurité moyenne | ~30 lignes |
| 20 | Gson partagé (une seule instance) | Qualité basse | ~10 lignes |
