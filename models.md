# Modèles cloud Ollama — Tailles de contexte & Input

Données extraites des pages https://ollama.com/library/{model} — tableau "Models", ligne taggée `:cloud`.

---

## Modèles avec variante cloud

| # | Modèle | Nom cloud | Contexte | Input |
|---|--------|-----------|----------|-------|
| 1 | deepseek-v4-flash | `:cloud` | 1M | Text |
| 2 | deepseek-v4-pro | `:cloud` | 1M | Text |
| 3 | deepseek-v3.2 | `:cloud` | 160K | Text |
| 4 | deepseek-v3.1 | `:671b-cloud` | 160K | Text |
| 5 | kimi-k2.6 | `:cloud` | 256K | Text, Image |
| 6 | kimi-k2 | `:1t-cloud` | 256K | Text |
| 7 | gemma4 | `:31b-cloud` | 256K | Text, Image |
| 8 | qwen3.5 | `:cloud` / `:397b-cloud` | 256K | Text, Image |
| 9 | qwen3-next | `:80b-cloud` | 256K | Text |
| 10 | qwen3-coder-next | `:cloud` | 256K | Text |
| 11 | qwen3-coder | `:480b-cloud` | 256K | Text |
| 12 | glm-5.1 | `:cloud` | 198K | Text |
| 13 | glm-5 | `:cloud` | 198K | Text |
| 14 | glm-4.7 | `:cloud` | 198K | Text |
| 15 | minimax-m2.7 | `:cloud` | 200K | Text |
| 16 | minimax-m2.5 | `:cloud` | 198K | Text |
| 17 | minimax-m2.1 | `:cloud` | 200K | Text |
| 18 | minimax-m2 | `:cloud` | 200K | Text |
| 19 | ministral-3 | `:3b-cloud` / `:8b-cloud` / `:14b-cloud` | 256K | Text, Image |
| 20 | devstral-small-2 | `:24b-cloud` | 256K | Text, Image |
| 21 | nemotron-3-super | `:cloud` | 256K | Text |
| 22 | nemotron-3-nano | `:30b-cloud` | 1M | Text |
| 23 | gemini-3-flash-preview | `:cloud` | 1M | Text, Image |
| 24 | gpt-oss | `:20b-cloud` / `:120b-cloud` | 128K | Text |
| 25 | rnj-1 | `:8b-cloud` | 32K | Text |

## Modèles SANS variante cloud

Ces modèles n'ont pas de tag `:cloud` (modèles locaux uniquement). Contexte pris du variant par défaut.

| # | Modèle | Contexte défaut | Input | Notes |
|---|--------|-----------------|-------|-------|
| 26 | deepseek-v3 | 160K | Text | Pas de cloud |
| 27 | deepseek-r1 | — | — | Pas dispo en cloud |
| 28 | qwen3 | 256K | Text | |

## Modèles non trouvés

Ces modèles sont dans `ThinkingCapabilities.kt` mais absents de la recherche cloud ou page 404 :

| # | Modèle | Statut |
|---|--------|--------|
| — | nemotron-3 | Page 404 (seuls super/nano existent) |
| — | gemini-3-flash | 1M, Text+Image (confirmé) |
| — | glm-4 | 198K (hérité de glm-4.7) |

---

## Résumé pour implémentation

La taille de contexte sera stockée dans `ModelEntity.contextSize`, utilisé comme défaut à la création d'un chat.

**Pattern de matching :** comme pour `ThinkingCapabilities`, on match par préfixe (longest key first).

```kotlin
// Pour les modèles cloud (tableau principal, valeur certaine)
"deepseek-v4-flash" to 1_000_000,
"deepseek-v4-pro" to 1_000_000,
"deepseek-v3.2" to 160_000,
"deepseek-v3.1" to 160_000,
"deepseek-v3" to 160_000,
"deepseek-r1" to 128_000, // pas de cloud, valeur latest
"kimi-k2.6" to 256_000,
"kimi-k2" to 256_000,
"gemma4" to 256_000,
"qwen3.5" to 256_000,
"qwen3-next" to 256_000,
"qwen3-coder-next" to 256_000,
"qwen3-coder" to 256_000,
"qwen3" to 256_000,
"glm-5.1" to 198_000,
"glm-5" to 198_000,
"glm-4.7" to 198_000,
"glm-4" to 198_000,
"minimax-m2.7" to 200_000,
"minimax-m2.5" to 198_000,
"minimax-m2.1" to 200_000,
"minimax-m2" to 200_000,
"ministral-3" to 256_000,
"devstral-small-2" to 256_000,
"nemotron-3-super" to 256_000,
"nemotron-3-nano" to 1_000_000,
"nemotron-3" to 256_000, // fallback famille super
"gemini-3-flash-preview" to 1_000_000,
"gemini-3-flash" to 1_000_000,
"gpt-oss" to 128_000,
"rnj-1" to 32_000,
```

**Défaut si aucun match :** 32K (valeur actuelle dans `SettingsDataStore`)

---

## Input types (pour usage futur — filtre UI ?)

La colonne Input indique les modalités acceptées :
- **Text** uniquement : majorité des modèles
- **Text, Image** : kimi-k2.6, gemma4, qwen3.5, ministral-3, devstral-small-2, gemini-3-flash-preview

Cette info pourra servir à afficher un badge "Vision" sur les modèles qui supportent les images, ou à activer/désactiver le bouton d'attachement d'image selon le modèle.
