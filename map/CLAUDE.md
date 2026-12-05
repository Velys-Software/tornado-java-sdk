# Carte des concepts — tornado-java-sdk

Une ligne par concept du SDK Java de l'API publique TornadoAPI. Tous les SDK partagent ces concepts ; seuls les fichiers changent. Petit dépôt : la carte tient en deux fichiers, sans dossier de
fiches. Le code reste la référence ; chaque ligne cite `chemin:ligne`. L'entrée du
dépôt reste [README.md](../README.md).

## Selon la question

| Question | Aller à |
|---|---|
| Qu'est-ce que X ? | la ligne ci-dessous, puis la source citée |
| Ce nom désigne deux choses ? Quel chemin est encore actif ? | [CONTEXT.md](CONTEXT.md) |
| Que touche un changement de X ? | la source citée et ses appelants ; si la question revient, écrire une fiche (voir Règles) |

## Concepts

Relevés sur `main` le 2026-12-05. Univers : `live` actif, `leftover` résiduel, `ghost` non branché.

| Concept | Ce que c'est | Univers | Source |
|---|---|---|---|
| client | Point d'entrée : clé API, URL de base, délais | live | `src/main/java/io/tornadoapi/sdk/TornadoClient.java:74` |
| client-options | Options de construction (URL, délai, nouvelles tentatives) | live | `src/main/java/io/tornadoapi/sdk/TornadoClient.java:582`, `:631`, `:649` |
| create-job | Création d'un job et ses options (format, résolution, découpe, live, destination) | live | `src/main/java/io/tornadoapi/sdk/TornadoClient.java:132`, `src/main/java/io/tornadoapi/sdk/model/CreateJobRequest.java:27`, `src/main/java/io/tornadoapi/sdk/model/JobOptionsBuilder.java:15` |
| job | Job renvoyé par l'API, avec son statut et ses fichiers | live | `src/main/java/io/tornadoapi/sdk/model/Job.java:80`, `src/main/java/io/tornadoapi/sdk/TornadoClient.java:143` |
| job-status | Statuts d'un job et statuts terminaux | live | `src/main/java/io/tornadoapi/sdk/model/JobStatus.java:12` |
| wait | Attente d'un job ou d'un lot jusqu'à un statut terminal | live | `src/main/java/io/tornadoapi/sdk/WaitOptions.java:12`, `src/main/java/io/tornadoapi/sdk/TornadoClient.java:206`, `:273` |
| bulk | Création de plusieurs jobs en une requête | live | `src/main/java/io/tornadoapi/sdk/TornadoClient.java:232`, `src/main/java/io/tornadoapi/sdk/model/BulkJobRequest.java:26` |
| batch | Lot : lecture, renommage, démarrage | live | `src/main/java/io/tornadoapi/sdk/TornadoClient.java:238`, `:243`, `:258`, `src/main/java/io/tornadoapi/sdk/model/Batch.java:23` |
| metadata | Métadonnées d'une URL, Short YouTube, vidéo d'émission Spotify | live | `src/main/java/io/tornadoapi/sdk/TornadoClient.java:296`, `:301`, `:311`, `src/main/java/io/tornadoapi/sdk/model/Metadata.java:24` |
| usage | Consommation du compte | live | `src/main/java/io/tornadoapi/sdk/TornadoClient.java:317`, `src/main/java/io/tornadoapi/sdk/model/Usage.java:30` |
| storage | Destination de stockage portée par le job ou par le compte | live | `src/main/java/io/tornadoapi/sdk/model/InlineStorage.java:21` |
| errors | Hiérarchie des erreurs par statut HTTP | live | `src/main/java/io/tornadoapi/sdk/TornadoException.java:9`, `src/main/java/io/tornadoapi/sdk/TornadoApiException.java:22` |
| retry | Nouvelles tentatives sur 429 et 5xx | live | `src/main/java/io/tornadoapi/sdk/TornadoClient.java:63` |
| webhook | Vérification et lecture des webhooks | live | `src/main/java/io/tornadoapi/sdk/webhook/TornadoWebhooks.java:35`, `:58`, `src/main/java/io/tornadoapi/sdk/webhook/WebhookSignature.java:12` |

## Règles

- Quand un concept demande plus qu'une ligne, créer `objects/<slug>.md` à partir du
  modèle de TornadoAPI (`internal-docs/map/_templates/object.md`) et lier la ligne.
- Ce fichier est la source ; `AGENTS.md` en est la copie générée par
  `python3 ../TornadoAPI/scripts/sync_map_entry.py --map-dir map`
  (depuis la racine du dépôt). Ne jamais éditer `AGENTS.md` à la main.
