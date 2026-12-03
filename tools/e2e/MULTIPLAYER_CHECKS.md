# 👥 Escenarios de multijugador y concurrencia

El bot de `tools/e2e` juega solo: nunca prueba qué pasa cuando **dos** jugadores tocan el mismo
estado al mismo tiempo. Esta guía cubre justo eso — con 2 clientes reales, o con 1 cliente real y
un segundo bot de Mineflayer levantado a mano (el mismo que ya usan `e2e.js` y el resto de la
suite: basta con un script corto que haga `createBot({host, port, username: 'Jugador2'})` contra
el mismo servidor de pruebas, ya en modo offline).

Cada escenario está pensado para confirmar algo puntual de cómo el plugin guarda su estado: por
jugador, por mundo, por chunk o en la propia entidad (aldeano). Por eso cada uno dice **dónde**
debería vivir ese estado antes de decirte qué esperar — así, si algo falla, sabes si el bug está
en el aislamiento entre jugadores o en el estado compartido.

## Preparación

Arranca el servidor de pruebas como en [README.md](README.md). Necesitas dos nombres de jugador
distintos conectados a la vez (`127.0.0.1:25566`, modo offline, cualquier nombre vale).

---

## 1. Mismo aldeano, mismo día, dos vendedores

**Dónde vive el estado:** el tope diario de 8 cajas vive en el `PersistentDataContainer` del
**aldeano** (claves `day`/`sold`), no en el jugador. Dos jugadores vendiéndole al mismo aldeano
deberían compartir el mismo tope.

1. `/summon villager ~2 ~ ~ {NoAI:1b,VillagerData:{profession:"minecraft:farmer",...}}` con un
   trato de zanahorias.
2. Jugador A agachado con una caja de zanahorias en la mano, clic derecho sobre el aldeano: se
   la compra.
3. Jugador B hace lo mismo, alternando con A, hasta llegar a 8 cajas compradas entre los dos.

**Qué deberías ver:** el aldeano deja de comprar cajas (a cualquiera de los dos) al llegar a 8,
no a 8 por jugador. Sin doble conteo ni condición de carrera si venden casi al mismo tiempo.

---

## 2. Divergencia al aceptar el resource pack

**Dónde vive el estado:** la aceptación/rechazo del pack vive en un mapa **por jugador**
(`ConcurrentHashMap<UUID, ...>`), no debería afectar a nadie más.

1. Jugador A acepta los dos packs (base y estación) al entrar.
2. Jugador B rechaza ambos.
3. Un admin corre `/season set autumn world` con los dos conectados.

**Qué deberías ver:** A se retextura (hierba/hojas de otoño); B se queda con las texturas de
vanilla, sin que se le vuelva a insistir. `/seasonpack resend` apuntado solo a B lo afecta solo
a B — A no recibe nada de nuevo.

---

## 3. `/season set` justo en medio de una acción

**Dónde vive el estado:** el calendario es **uno por mundo** (`calendar_data.yml`); un cambio de
estación debería llegarle a todos los jugadores de ese mundo al mismo tiempo, sin importar qué
estén haciendo.

1. Jugador A se mete dentro de un invernadero, justo antes de que un cultivo intente crecer.
2. En ese instante, un admin corre `/season set winter world`.

**Qué deberías ver:** sin errores ni excepciones en la consola del servidor; no se aplica el
efecto de la estación vieja y la nueva en el mismo tick. La BossBar de **todos** los jugadores de
ese mundo se actualiza igual (incluido alguien AFK que no esté mirando la pantalla).

---

## 4. Límite por-jugador contra límite por-mundo

**Dónde vive el estado:** el HUD (`/season hud`) es **por jugador**; la estación en sí es
**por mundo**. Un cambio de estación no debería tocar la preferencia de HUD de nadie.

1. Jugador A apaga su HUD (`/season hud`).
2. Jugador B lo deja encendido.
3. Un admin cambia la estación con los dos en el mismo mundo.

**Qué deberías ver:** el HUD de A sigue oculto después del cambio; el de B se actualiza con la
estación nueva. El cambio de estación no "reactiva" el HUD de A.

---

## 5. Carrera en el registro de hielo por chunk

**Dónde vive el estado:** el hielo que coloca el propio plugin se rastrea **por chunk**, no por
jugador; dos jugadores actuando en el borde del mismo chunk comparten ese registro.

1. En invierno, busca un estanque en taiga que esté justo en el borde de un chunk
   (F3+G para ver las líneas).
2. Jugador A rompe hielo del plugin en su lado del borde mientras Jugador B coloca hielo normal
   (de cubo) en el otro lado, casi al mismo tiempo.

**Qué deberías ver:** sin entradas duplicadas ni "fantasma" en el registro; el hielo normal de B
nunca se confunde con el del plugin, y romper el de A no afecta al de B.

---

## 6. Concurrencia entre regiones de Folia

*Baja prioridad / opcional:* el servidor real de este proyecto corre **Paper normal**, no Folia,
así que este escenario no se monta salvo que en algún momento se despliegue en Folia. El código
usa FoliaLib de forma consistente para esto, pero no hay un despliegue real contra el que probarlo
hoy. Si eso cambia, retomar este escenario antes de ese despliegue: dos jugadores lejos entre sí
(regiones distintas) interactuando a la vez con invernaderos/bodegas/cajas, buscando
`ConcurrentModificationException`, lecturas obsoletas de un campo `volatile`, o bloqueos.

---

## 7. Comida que cambia de dueño

**Dónde vive el estado:** la decadencia se evalúa **por jugador**, cada 1200 ticks (60 s), al
revisar su propio inventario. Un ítem que cambia de dueño no debería "perderse" ese seguimiento.

1. Jugador A empaqueta comida en una caja (agachado, clic derecho al aire con ≥9 unidades).
2. A se la pasa a B por un cofre o un trueque directo.
3. Espera a que pase suficiente tiempo de juego en verano para que esa comida debería pudrirse.

**Qué deberías ver:** la comida se pudre igual en el inventario de B que si se hubiera quedado en
el de A — el cambio de dueño no reinicia ni se salta el seguimiento de frescura.

---

## Criterio de paso

Para cada escenario: cero excepciones nuevas en la consola del servidor, el estado observado
coincide con el "qué deberías ver", y reiniciar el servidor después no revela que quedó algo
corrupto o duplicado (por ejemplo, revisa que el aldeano del escenario 1 no reaparezca con un
tope ya gastado al día siguiente del calendario).

Si algo no coincide, anota el número del escenario y lo que viste, igual que en
[MANUAL_CHECKS.md](MANUAL_CHECKS.md).
