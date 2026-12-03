# ✅ Checklist de publicación

Esto responde una sola pregunta: **¿esta versión está lista para publicarse?** Está pensado para
que lo corra una sola persona, en local, sin infraestructura de pago ni un equipo detrás —
Gradle, el arnés Node/Mineflayer que ya existe en `tools/e2e/`, y un puñado de bots reutilizando
ese mismo arnés.

## 1. Matriz de compatibilidad de versiones

No es un resultado histórico de una sola vez: repite estas filas antes de **cada** release, para
pescar una regresión que solo aparece en una versión concreta.

| Versión de Paper | Java | Qué correr | Qué esperar |
|---|---|---|---|
| **1.21.11** (primaria, la que compila `paper-api`) | 21 | `./gradlew test shadowJar`, `tools/e2e/run-local.sh <server> <java21> 1.21.11 --nature`, los validadores de `tools/resourcepack/`, y el job `smoke-test` de CI (ya corre solo en cada push/PR) | 287/287 tests, 103/103 comprobaciones e2e, 0 errores en los validadores de pack, smoke-test en verde |
| **26.1.2** | 25 | `tools/e2e/run-local.sh <server> <java25> 26.1.2 --nature` | 103/103, sin regresión desde la última vez que se corrió |
| **26.3** | 25 | El smoke test de consola (automatizado en CI, sin bot) + una pasada manual reducida de la Pasada A de [MANUAL_CHECKS.md](MANUAL_CHECKS.md) con tu propio cliente | Sin errores. Mineflayer todavía no soporta el protocolo de 26.3, así que no hay cobertura de bot ahí — repite este paso manual hasta que lo soporte. |

## 2. Criterios de salida

En orden. Si algo falla, se arregla y se vuelve a empezar desde el paso 1 (o se documenta
explícitamente como un problema conocido que se acepta para este release) — nunca se salta un
paso para "ahorrar tiempo".

1. `./gradlew test` — 287/287 en verde.
2. `./gradlew shadowJar` — los 5 jars compilan.
3. `tools/e2e/run-local.sh <server> <java21> 1.21.11 --nature` — 103/103, sin `ERROR`/`WARN`/`Exception` de los plugins en el log.
4. Validadores de `tools/resourcepack/` (`PackMetaCheck`, `ClientPackCheck`) contra los packs recién generados — sin excepciones.
5. Checklist manual de la Pasada A ([MANUAL_CHECKS.md](MANUAL_CHECKS.md)) recorrido en la versión primaria — sin discrepancias visuales sin resolver (o explícitamente aceptadas).
6. Escenarios de [MULTIPLAYER_CHECKS.md](MULTIPLAYER_CHECKS.md) corridos al menos una vez con 2 clientes o un cliente + un segundo bot — sin bug de aislamiento de estado sin resolver.
7. `node tools/e2e/perf/run-load-scenarios.js` corrido al menos una vez contra un servidor real — todos los escenarios en verde, sin excepciones nuevas, el `soak` sin degradación sostenida de MSPT.
8. Matriz de la sección 1 (26.1.2 completo + 26.3 smoke/manual) sin regresiones desde el último release.
9. El job `smoke-test` de CI en verde en el commit que se va a etiquetar (ya corre solo; revisa el resultado en GitHub Actions en vez de repetirlo a mano).

Si algo de esto no se corrió para un release en particular, dilo explícitamente al documentarlo
(por ejemplo en el `CHANGELOG.md`) en vez de dar por hecho que pasó.
