# 👀 Revisión visual con tu cliente de Minecraft

El bot no puede *ver* la pantalla. Esta guía sirve para comprobar a ojo lo visual con tu propio Minecraft **1.21.11** (Java Edition), entrando al servidor de pruebas local.

## 1. Conectarte
1. Arranca el servidor de pruebas como se explica en [README.md](README.md). Debe aparecer `Done` en la consola.
2. En Minecraft: **Multijugador → Conexión directa →** `127.0.0.1:25566`.
   El servidor está en modo *offline* y solo escucha en tu propio equipo (`127.0.0.1`), así que nadie de fuera puede entrar.
3. Hazte operador escribiendo en la consola del servidor (o por RCON con `node tools/e2e/rcon-cli.js testserver/server.properties op <tu_nombre>`):
   ```
   op <tu_nombre>
   ```

## 2. Qué mirar

| # | Prueba | Comandos (en el chat del juego) | Qué deberías ver |
|---|---|---|---|
| 1 | Título de estación | `/season set winter world` | Título **Invierno** con degradado y el subtítulo "Comienza una nueva estación · Año N", con un sonido de campanilla. |
| 2 | HUD | `/season hud` | Una BossBar arriba: `Invierno (Temprano) · Día 1/7 · Año N · X°C Banda`, de color blanco en invierno. Vuelve a escribirlo para ocultarla. |
| 3 | Reloj | `/give @s clock` y clic derecho | La fecha y la temperatura en la barra de acción, encima del inventario. |
| 4 | Frío | `/gamemode survival`, `/time set noon`, `/fillbiome ~-10 -64 ~-10 ~10 -50 ~10 minecraft:snowy_plains` y espera 2 s | **Escarcha en los bordes de la pantalla** (como en la nieve polvo), el icono de Lentitud y el aviso "Hace un frío helado…". La vida **no baja**. |
| 5 | Protección con cuero | `/give @s leather_helmet` y póntelo | La escarcha desaparece en unos segundos y deja de aplicarse la Lentitud. |
| 6 | Calor | `/season set summer world`, `/fillbiome ~-10 -64 ~-10 ~10 -50 ~10 minecraft:desert`, de día y al sol | El aviso "El calor es sofocante…" y que el hambre baja algo más rápido de lo normal. |
| 7 | Lore de comida | `/give @s bread 3` y espera ~1 minuto (o abre y cierra un cofre que lo contenga) | En el tooltip del pan: **Frescura: Fresco** en verde. |
| 8 | Comida rancia | Con el pan en la mano: `/pantry setfresh 30` | El tooltip pasa a **Rancio** en amarillo. Al comerlo, tienes Hambre unos segundos. |
| 9 | Ahumado | Cocina carne cruda en un **ahumador** y sácala | Tooltip con **Conservación: Ahumado** en dorado. El ahumador sigue cocinando el resto. |
| 10 | Compost | `/give @s rotten_flesh 16` y clic derecho en un compostador | Las partículas verdes y que el nivel del compostador sube a veces (30 %). |
| 11 | Precios de invierno | `/season set winter world`, `/summon villager ~2 ~ ~ {NoAI:1b,Xp:10,VillagerData:{profession:"minecraft:farmer",level:2,type:"minecraft:plains"},Offers:{Recipes:[{buy:{id:"minecraft:carrot",count:22},sell:{id:"minecraft:emerald",count:1},maxUses:99}]}}` y clic derecho sobre él | En el trato de zanahorias, el **22 tachado** y al lado **16**; en la barra de acción, "Precios de Invierno". Al cerrar y volver en verano (`/season set summer world`), vuelve a 22 sin tachar. |
| 12 | Feria de verano | `/season set summer world`, `/summon wandering_trader ~2 ~ ~ {NoAI:1b}` y clic derecho | Al final de la lista, hielo, hielo compacto y hielo azul; en la barra de acción, "Feria de Verano: ofertas de temporada". |
| 13 | Resource pack | Al entrar, acepta el pack (dos avisos: base y estación); `/season set autumn world` | La hierba y las hojas de roble se vuelven doradas y naranjas tras recargar texturas un par de segundos. Las de abeto y abedul no cambian (el juego las pinta con color fijo). |
| 14 | Caja con modelo | `/give @s carrot 9`, agáchate y haz clic derecho al aire | La caja se ve como una caja de madera con zanahorias en la tapa, no como un barril. |
| 15 | Icono de estación | `/season hud` | En la BossBar, el icono de la estación (una hoja en otoño) delante del nombre. |

## 3. Casos límite (invernadero, bodega, módulos desactivados, mundos sin estación)

El bot de `tools/e2e` no piensa en estos casos por su cuenta; hay que probarlos a mano. Sigue en el mismo servidor de pruebas.

| # | Prueba | Comandos (en el chat del juego, o en la consola donde se indique) | Qué deberías ver |
|---|---|---|---|
| 16 | Techo de invernadero con un hueco | Techo de cristal sobre el cultivo con un hueco de 1 bloque; `/season greenhouse` parado sobre el cultivo | Debería decir que **no** es invernadero (el hueco rompe el techo). Tapa el hueco y repite: ahora sí debería contar. |
| 17 | Techo con bloque transparente no-cristal | El mismo techo, pero con hielo u hojas en vez de cristal | No debería contar como invernadero: `greenhouse.require-glass-ceiling` exige cristal de verdad, no cualquier bloque transparente. |
| 18 | Invernadero a caballo entre dos chunks | Construye el invernadero cruzando el límite de un chunk (activa las líneas de chunk con F3+G) | Debería detectarse igual que uno dentro de un solo chunk, sin errores en la consola del servidor. |
| 19 | Invernadero bajo tierra, sin ver el cielo | Techo de cristal sobre el cultivo, pero con más bloques sólidos encima del cristal (no se ve el cielo desde ahí) | No debería contar como invernadero: el cristal necesita ver el cielo de verdad, no solo estar libre de obstrucciones por debajo. Si hay otra capa de cristal más arriba que sí vea el cielo, esa sí debería contar. |
| 20 | Invernadero cerca del límite de altura del mundo | Cultivo y techo de cristal cerca de Y=319 (el límite del mundo) | No debería haber ningún error en la consola al evaluarlo (el escaneo del techo no debe salirse del mundo). |
| 21 | Bodega con puerta | Bodega sellada con una puerta, trampilla o portón normal hacia una zona con cielo abierto; `/pantry cellar` parado dentro, primero con la puerta cerrada y luego abierta | Cerrada debería seguir contando como bodega fría (una puerta cerrada cuenta como pared, aunque Minecraft no bloquee la luz real a través de ella); abierta debería dejar de contar. |
| 22 | Bodega de dos niveles | Dos bodegas sin luz del cielo, una debajo de la otra; `/pantry cellar` en cada nivel | Ambos niveles deberían detectarse como bodega fría cada uno por su cuenta. |
| 23 | Desactivar el invernadero (core) | `greenhouse.enabled: false` en `plugins/SovereignSeasons-Core/config.yml`, luego `/season reload` | Sin errores en consola. `/season greenhouse` debería avisar que el invernadero está desactivado, y los cultivos de invierno deberían pausarse igual que sin invernadero. |
| 24 | Desactivar la descomposición (pantry) | `decay.enabled: false` en el `config.yml` de Pantry, luego `/pantry reload` | Sin errores en consola. La comida no debería perder frescura con el tiempo; `/pantry inspect` debería decirlo claramente en vez de mostrar datos de descomposición. |
| 25 | Desactivar la movilidad (logistics) | `mobility.enabled: false`, luego `/logistics reload`; camina por nieve profunda | Sin errores en consola. Ya no deberías recibir Lentitud por la nieve ni el barro. |
| 26 | Desactivar los precios estacionales (commerce) | `seasonal-prices.enabled: false`, luego `/commerce reload`; comercia con un aldeano en invierno | Sin errores en consola. El precio debería quedarse en el normal de vanilla, sin tachado ni aviso de temporada. |
| 27 | Desactivar el pack base (resourcepack) | `packs.base: false` en su `config.yml` y **reinicia el servidor** (este módulo no tiene recarga en caliente) | Al entrar no debería ofrecerse ningún pack; `/seasonpack status` debería confirmar que el pack base está desactivado. |
| 28 | Nether sin estación | Viaja al Nether con los módulos activos en el overworld; `/season hud` | El HUD no debería mostrar ninguna estación (el Nether no está en `calendar.enabled-worlds`); comida, movilidad y comercio deberían seguir usando solo temperatura, sin nada raro. |
| 29 | End sin estación | Viaja al End; `/season hud` y `/season info` | Igual que el Nether: sin estación, sin errores, sin HUD de estación. |

Si desactivaste algo para estas pruebas, no olvides volver a poner `enabled: true` (y reiniciar si corresponde) antes de seguir con el resto de las comprobaciones.

Si algo no se ve como dice la tabla, anota el número de la prueba y lo que viste, y lo revisamos.

Esta guía es para un solo jugador. Para los casos donde importa que haya dos a la vez (aislamiento
de estado por jugador/mundo/chunk/aldeano), sigue [MULTIPLAYER_CHECKS.md](MULTIPLAYER_CHECKS.md).
