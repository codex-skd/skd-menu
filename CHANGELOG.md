# Changelog — SKD Menu
## [1.7.1] - 2026-12-18

### Changed

- Versión de alineación con las demás líneas (1.21.1 y 26.1.2): traducción `es_es.json` unificada en las tres. Sin cambios funcionales en esta línea.

## [1.7.0] - 2026-12-18

### Added

- **Tema "settlement"** (colonia medieval): paleta de piedra, madera y dorado, fondo propio (`bg_settlement.png`, castillo en construcción sobre un asentamiento de bloques al amanecer), botones de piedra y paneles con marco de tablones propios (`settlement_*.png`), pensado para MineColonies Settlement. Sin música propia. Se elige en ajustes o con `"theme": "settlement"` en `menu.json`.

## [1.6.1] - 2026-12-13

### Fixed

- **Botón de tema de los ajustes sin efecto**: en algunos entornos la lista de temas incluidos salía solo con "exploration", así que el botón recorría siempre el mismo tema. Ahora majestic, warhost y enchantventure siempre aparecen y se pueden elegir.

## [1.6.0] - 2026-12-11

### Added

- **Secciones plegables en Controles > Asignar teclas**: clic (o Intro/Espacio) en el titulo de una seccion la pliega o despliega (flecha ▶/▼); boton "Plegar todo / Desplegar todo" en el pie. Las secciones plegadas se guardan en `user.json` (`collapsedKeyCategories`). Una seccion plegada con una tecla en conflicto sale en rojo.

### Changed

- **Orden alfabetico**: las secciones de teclas y las teclas de cada seccion se ordenan por su nombre traducido (sin distinguir mayusculas ni tildes), tambien las de vanilla.

## [1.5.0] - 2026-12-11

### Added

- **Tema "enchantventure"** (violeta y cian): violeta intenso con runas turquesa y atardecer naranja, fondo propio (`bg_enchantventure.png`, islas flotantes con cristales, portal rúnico y dragón violeta) y pista ambiental propia (`enchantventure_dream.ogg`, evento `music.enchantventure.dream`), pensado para EnchantVenture. Se elige en ajustes o con `"theme": "enchantventure"` en `menu.json`.

## [1.4.0] - 2026-12-10

### Added

- **Tema "warhost"** (atardecer): carbón y piedra con acento ámbar y cobre, estandartes rojos, fondo propio (`bg_warhost.png`, fortaleza con dragón al atardecer) y pista ambiental propia (`warhost_dawn.ogg`, evento `music.warhost.dawn`), pensado para The History / Warhost. Se elige en ajustes o con `"theme": "warhost"` en `menu.json`.

## [1.3.3] - 2026-12-10

### Added

- **Tema "majestic"** (paleta nocturna): azul marino y violeta profundos con acento oro y brillo amatista, pensado para packs de estetica arcana/astral (p. ej. The Majestic Adventure). Incluye fondo propio (`bg_majestic.png`) y pista ambiental propia (`majestic_night.ogg`, evento `music.majestic.night`). Se elige en ajustes o con `"theme": "majestic"` en `menu.json`.

### Fixed

- **El boton de tema de Ajustes no cambiaba de tema en el modpack**: la lista de temas incluidos solo se sabia leer cuando los recursos del mod eran una carpeta o un jar normal; bajo NeoForge llegan por otro protocolo y la lista quedaba solo con "exploration". Ahora se leen con la API de ficheros de Java para cualquier protocolo, con una lista de respaldo ("majestic"). Los fallos al listar temas se registran como WARN en vez de DEBUG.

## [1.3.2] - 2026-12-07

### Fixed

- **Linea de log de la musica del menu enganosa**: "Menu music selected" se escribia durante la carga del juego,
  antes de registrar los sonidos, y siempre decia `exists=false`. Ahora se escribe una vez terminada la carga, y solo
  avisa (WARN) si la pista del tema no existe de verdad. La musica suena igual que antes.

## [1.3.1] - 2026-12-06

### Fixed

- **Botones de otros mods que aparecen tarde** (p. ej. el engranaje de configuracion de Supplementaries/Moonlight):
  un chequeo por fotograma en la pantalla de titulo los detecta tambien, y salen ocultos por defecto.

## [1.3.0] - 2026-12-06

### Added

- **Pantallas de carga con el tema**: la carga del mod y la carga temprana usan el fondo de
  Exploration (`bg_exploration.png`), los logos del tema y los colores de su paleta en la barra. En
  `loading.json`, imagen/logo/banner/colores en blanco (o con los valores antiguos) significan
  "usar el tema"; un valor propio sigue ganando.
- **Fondo translucido en el menu de pausa**: dentro de un mundo, el fondo del tema se dibuja con
  opacidad `background.pauseAlpha` (0.0-1.0, por defecto `0.25`) para que se vea el juego detras.
  Titulo, opciones y demas menus siguen opacos.
- **Opacidad de la pausa configurable por el jugador**: nuevo `pauseAlpha` en `user.json` (negativo =
  usar el del tema) y slider "Opacidad del menu de pausa" (pasos de 5 %) en la pantalla de ajustes.
- **Botones de otros mods en la pantalla de titulo**: los widgets que otros mods anaden a la pantalla de
  titulo se detectan (ids `ext:<clase>` en `user.json` > `buttons`) y se pueden ocultar y mover como los
  botones propios, desde los ajustes y el modo "Editar botones". Salen ocultos por defecto; se activan en
  los ajustes. El logo del propio SKD no cuenta como boton ajeno.

### Changed

- Carga temprana: el color de las bandas (ventana que no es 16:9) pasa a `#171012`, la media de los bordes
  del fondo.

## [Unreleased]

### Fixed

- **CI**: `PUBLIC_OPTIONAL` vuelve a `"LICENSE NOTICE libs/"`. La allowlist habia crecido
  `wiki/ mkdocs.yml .github/`, que podia publicar la wiki privada y los workflows del repositorio
  en el snapshot publico.

### Added

- **`LICENSE`**: el mod declara `mod_license=All Rights Reserved` en `gradle.properties`, pero no
  habia fichero de licencia, asi que el snapshot publico no declaraba sus terminos.
- **README: documentada la pantalla de carga, que existia y no estaba en la lista de features.**
  Esta linea si la tiene — `EarlyDisplayInstaller` y `LoadingConfig`, con su propio
  `config/skd_menu/loading.json` para fondo, logo, banner y barra de progreso, mas el tema de la
  early window de NeoForge. La equivalente de 1.21.1 se elimino en `beta.4` por no renderizarse de
  forma fiable en recargas de resource pack de servidor, asi que se documento como **solo 26.2**.
## [1.2.7] - 2026-10-30

### Changed

- **Variables de CurseForge**: `docs/curseforge/project_vars.md` pasa a `docs/curseforge/project.env` (formato env: `PROJECT_ID`, `GAME_VERSIONS`, `RELEASE_TYPE`, `RELATIONS`). La documentación genérica se centraliza en `codex-docs/reference/CURSEFORGE.md` y los scripts de subida y consulta leen el nuevo fichero.
- **Sin cambios en el mod**: solo documentación y tooling. Versión **exenta de subida a CurseForge** (no hay JAR nuevo que publicar); se versiona por ser un cambio de proceso importante.

## [1.2.6] - 2026-10-29

### Changed

- **Tokens de CurseForge**: el token de subida y la clave Core ya no se guardan en `docs/curseforge/project_vars.md`; se leen de las variables de entorno de usuario `API_MOD_UPLOAD_CURSEFORGE` y `API_MOD_GET_CURSEFORGE`. Los scripts de subida y consulta se han adaptado y la documentación se ha actualizado.
- **Sin cambios en el mod**: solo documentación y tooling. Versión **exenta de subida a CurseForge** (no hay JAR nuevo que publicar); se versiona por ser un cambio de proceso importante.

## [Unreleased]

### Fixed

- **CI**: `PUBLIC_OPTIONAL` vuelve a `"LICENSE NOTICE libs/"`. La allowlist habia crecido
  `wiki/ mkdocs.yml .github/`, que podia publicar la wiki privada y los workflows del repositorio
  en el snapshot publico.
- **README ya no promete una feature que no existe en esta linea.** La descripcion y la lista de
  features anunciaban la pantalla de carga personalizada, pero se elimino en `beta.4` porque no se
  renderizaba de forma fiable durante las recargas de resource pack de servidor en modpacks grandes.
  En 1.21.1 no queda codigo de pantalla de carga (`EarlyDisplayInstaller` y `LoadingConfig` solo
  existen en la rama 26.2).

### Added

- **`LICENSE`**: el mod declara `mod_license=All Rights Reserved` en `gradle.properties`, pero no
  habia fichero de licencia, asi que el snapshot publico no declaraba sus terminos.
## [Unreleased]

### Fixed

- **CI**: `PUBLIC_OPTIONAL` vuelve a `"LICENSE NOTICE libs/"`. La allowlist habia crecido
  `wiki/ mkdocs.yml .github/`, que podia publicar la wiki privada y los workflows del repositorio
  en el snapshot publico.

### Added

- **`LICENSE`**: el mod declara `mod_license=All Rights Reserved` en `gradle.properties`, pero no
  habia fichero de licencia, asi que el snapshot publico no declaraba sus terminos. Ahora lo hace,
  en linea con el resto de mods de la coleccion.

---


## [1.2.5] - 2026-09-02

### Fix

- **Fondo negro en la pantalla de carga durante un reload de recursos**: si las dimensiones de la
  textura de fondo no se podían resolver mientras el `ResourceManager` se estaba reconstruyendo
  (`TextureResolver.dimensions()` devolvía `null`), `renderCoverImage` hacía un blit de una región
  de 1×1 píxel estirada a pantalla completa — un rectángulo casi negro. Ahora las dimensiones se
  leen primero del classpath (`/assets/<namespace>/<path>`, disponible durante el reload) y, si
  aún no se conocen, la imagen se dibuja con un blit de textura completa estirada en vez del
  camino 1×1.

### Technical

- `TextureResolver.cacheDimensionsFromIdentifier`: intento previo vía classpath antes del
  `ResourceManager`.
- `LoadingOverlayMixin.renderCoverImage`: rama de respaldo cuando `dimensions()` es `null`.
- Sin cambios en la lógica de cierre del overlay: en 26.2 la finalización del reload vive en
  `LoadingOverlay#tick` (que el mixin no reemplaza y que ya lleva la guarda anti-bucle de
  NeoForge), así que la rama 26.2 nunca tuvo el cuelgue que sí afectaba a la línea 1.21.1.


## [1.2.4] - 2026-08-19

### Fix

- **Crash al arrancar con NeoForge `26.2.0.57`**: el botón "Mods" del menú principal usaba `net.neoforged.neoforge.client.gui.ModListScreen`, clase que NeoForge movió a `net.neoforged.neoforge.client.gui.modlist.ModListScreen` (y sustituyó el constructor público por el factory estático `create(Screen)`). Provocaba un `NoClassDefFoundError` en `Minecraft.<init>` que crasheaba el juego antes de mostrar el menú.
- **Actualización de NeoForge**: actualizado de 26.2.0.45-beta a 26.2.0.57.


## [1.2.3] - 2026-08-18

### Change

- **Actualización de NeoForge**: actualizado de 26.2.0.37-beta a 26.2.0.45-beta.
- **Nombre de JAR con versión del cargador**: el artefacto ahora se compila como `skd_menu-26.2-neoforge-26.2.0.45-beta-1.2.3.jar`.
- **Documentación del workflow**: actualizada `docs/WORKFLOW_SKD_MENU_26-2.md` para reflejar la nueva rama de trabajo.


## [1.2.2] - 2026-08-12

### Change

- **Nombre de JAR con versión del cargador**: el artefacto ahora se compila como `skd_menu-26.2-neoforge-26.2.0.37-beta-1.2.2.jar` (se añade la versión de cargador/NeoForge al nombre del archivo). Empaquetado y documentación; sin cambios de funcionalidad.

## 1.2.0 (2026-08-03)

### Features
- Instalación automática del theme de la carga temprana (early display) de NeoForge: en el primer arranque el mod escribe `config/fml/theme-skd.json` + sprites (fondo, banner, barra blanca con borde) y configura `config/fml.toml` (early window activo, theme `skd`, ventana 16:9). El theme se aplica desde el 2º arranque (el early display carga antes que los mods).

## 1.1.0 (2026-08-03)

### Features
- Pantalla de carga personalizada: se sustituye el loading de Minecraft (Mojang) por una pantalla de marca configurada desde `config/skd_menu/loading.json` — fondo estático (misma imagen que el menú, configurable, con soporte de URL), banner arriba a la izquierda y logo del mod arriba a la derecha (ambos ocultables), y barra de progreso propia.
- Barra de progreso propia: marco ornamentado (`bar_track`) con relleno degradado violeta→magenta dibujado *detrás* del marco (solo se ve a través de la ranura transparente), recortado según el progreso y con glow opcional.
- Theme para la carga temprana de NeoForge (early display): fondo, banner y barra de progreso blanca con borde vía `config/fml/theme-*.json` + sprites.

### Changes
- Nueva config `config/skd_menu/loading.json` (fondo, banner, logo, barra con posición/tamaño/colores).
- Imágenes sin uso retiradas (icono duplicado y frames de animación de fondo sin uso).

## 1.0.2 (2026-08-02)

### Refactor
- Clases `SKDMenu` → `SkdMenu` y `SKDMenuClient` → `SkdMenuClient` para cumplir la convención de nomenclatura del proyecto. Sin cambios de config ni de gameplay.

## 1.0.1 (2026-07-30)

### Changes
- Adjusted default button layout (Options, Quit, Friends, Mods repositioned) and restored `buttons.globalImage` to the bundled button texture (Options' one-off custom image URL removed)

## 1.0.0 (2026-07-30)

First stable release. New default configuration: fixed layout with percentage-based positions for singleplayer/multiplayer/options/quit/friends/mods, realms/language/accessibility hidden, and a custom image on the Options button.

## 0.0.0-beta.15 (2026-07-30)

### Fix
- Fixed HTTP(S) image URLs never actually applying to buttons/backgrounds/logos: the async download callback was registering the GPU texture off the render thread, which silently fails (wrong GL context). Texture registration now runs on the render thread.

### Features
- `hideText` on `buttons.defaults`/`buttons.custom`: hides the button's label, showing only its image
- Buttons with a custom image now react to hover/focus (translucent highlight) and disabled state (darken), matching vanilla button feedback — previously a custom image looked static regardless of mouse state
- New default button layout and images: fixed positions/sizes for singleplayer, multiplayer, options, quit, friends, mods (percentage-based, matching a reference in-game layout); realms/language/accessibility hidden by default; `buttons.globalImage` now defaults to a bundled button texture (`button_default.png`)

## 0.0.0-beta.14 (2026-07-29)

### Fix
- Fixed a client crash (`IllegalArgumentException: Scissor ... is out of bounds`) that could happen with `buttonAnimation.type: "slide_right"` (the default) when a button's configured width is too narrow for its label. Minecraft auto-scrolls text that doesn't fit a button, and if that button is also positioned off the left edge of the screen (as it briefly is during the slide-in animation), the resulting clipping rectangle went negative, which this Minecraft version rejects outright instead of clamping. The slide animation now never pushes a button's X below 0. Also enforced a 20px minimum button width (`buttons.defaults[].width`, `buttons.custom[].width`) as a second safety net.

## 0.0.0-beta.13 (2026-07-29)

### Changes
- **Breaking**: `x`/`y` fields (logos, title, image overlays, default buttons, custom buttons) are now a **percentage (0-100)** of the current window width/height instead of pixels. A fixed position now scales proportionally when the window is resized, instead of staying at a fixed pixel that ends up out of place at a different window size. `-1`/`-999` sentinel values ("automatic"/"hidden") are unchanged. `width`/`height` fields remain in pixels.
- Added `width` to `buttons.defaults` (pixels, `-1` = automatic default width per button)

## 0.0.0-beta.12 (2026-07-29)

### Fix
- Default buttons (`buttons.defaults`) no longer depend on the game's language to be identified. Previously they were matched by comparing the vanilla button's *translated* text against an English substring (e.g. `"singleplayer"`), which silently failed in any non-English locale. Now the mod hides every vanilla title-screen button by class (`Button`/`SpriteIconButton`) regardless of text, and builds its own replacement buttons using Minecraft's own translation keys (`menu.singleplayer`, `menu.multiplayer`, `menu.online`, `menu.options`, `menu.quit`, `gui.friends.open`, `options.language`, `accessibility.onboarding.accessibility.button`, `fml.menu.mods`) and the exact vanilla actions, so labels stay correctly localized and positioning/hiding/custom images work in any language

### Changes
- Added `friends` as a 9th recognized default button ID; dropped the dev-only `tw` badge (only ever shown when running from an IDE, never in a real build) from the recognized ID list — no longer needed since it's never present for players
- `realms` is no longer hidden by default (the overlap bug that caused this in beta.11 no longer exists now that vanilla buttons are always fully replaced)

## 0.0.0-beta.11 (2026-07-29)

### Features
- Fixed single background image with a smooth zoom ("breathing") effect, replacing the rotating-frame background as the default (`background.type: "image"`, `background.image.effect`)
- Aspect-ratio preserving `cover` fit for the background image (`background.image.fit`), avoiding distortion on small/uncommon window sizes
- Two fixed corner logos, independently configurable (`logos.topLeft`, `logos.topRight`)
- Image references (background, logos, title, overlays, button images) now support 3 sources: mod-bundled asset, local file path, or `http(s)://` URL (`TextureResolver`)
- `buttons.defaults` is now pre-populated with all 8 recognized button IDs (`singleplayer`, `multiplayer`, `realms`, `options`, `quit`, `language`, `accessibility`, `mods`), each defaulting to automatic positioning (`x`/`y`: `-1`) and `hide: false`
- Per-button custom image (`buttons.defaults[].image`, `buttons.custom[].image`) and a generic fallback image for all buttons (`buttons.globalImage`)
- New `docs/CONFIG.md` with the full config reference

### Changes
- Custom buttons (`buttons.custom`) without both `x` and `y` explicitly defined are now hidden (not created), instead of auto-stacking below the default buttons
- New default images: fixed background, top-left logo, and top-right logo (AI-generated)
- Center title is now hidden by default (`title.type: "hidden"`) instead of showing a leftover placeholder image
- Recognized default button IDs now include `realms` and `tw` (a NeoForge dev/test badge); both are hidden by default, fixing an overlap where these untracked vanilla widgets sat on top of the repositioned Multiplayer/Realms buttons

## 0.0.0-beta.10 (2026-07-27)

### Features
- New default background images: Codex epic landscape, dragon storm, ancient library

## 0.0.0-beta.9 (2026-07-27)

### Features
- Custom Stalking Dragons logo as default title image
- Title image animated zoom/pulse effect (`title.animated`, `animRange`, `animSpeed`)
- Graphify knowledge graph generated

## 0.0.0-beta.8 (2026-07-27)

### Features
- Title system: `type` can be `"image"`, `"vanilla"`, or `"hidden"`. Default: custom image with dragon logo at top-left
- Image overlays now support `enabled` flag and auto top-right positioning (x=-1, y=-1)
- Button system restructured: `buttons.defaults` list with per-button hide/position, custom buttons auto-place below defaults

## 0.0.0-beta.7 (2026-07-27)

### Changes
- Configs reorganizados: `config/skd_menu/menu.json` + `config/skd_menu/menu-common.toml`
- Template `neoforge.mods.toml` con descripción real, autores y créditos
- Añadido `temp/` y `graphify-out/`
- Audit items marcados como completados

## 0.0.0-beta.6 (2026-07-27)

### Fix
- Crash on launch: `extractPanorama` method doesn't exist on `TitleScreen`. Removed injection, now cancels `extractRenderState` directly instead.

## 0.0.0-beta.5 (2026-07-27)

### Fix
- Corrected `blit()` UV coordinates for `GuiGraphicsExtractor` (new 26.2 API uses normalized float UV 0.0–1.0, not pixel coords)

## 0.0.0-beta.4 (2026-07-27)

### Features
- Default animated background with 3 AI-generated fantasy images (cycling every 8s)
- Custom panorama config structure

## 0.0.0-beta.3 (2026-07-27)

### Features
- Custom 360° panorama: 6-image cube panorama (`background.type: "custom_panorama"`)
- Button slide-right animation (`buttonAnimation.type: "slide_right"`)
- External image loading for panorama faces and backgrounds

### Changes
- Config renamed from `skd_menu_menu.json` to `skd_menu.json`

## 0.0.0-beta.2 (2026-07-27)

### Fix
- NeoForge dependency changed from 26.2.0.35-beta to 26.2.0.32-beta for compatibility

## 0.0.0-beta.1 (2026-07-27)

### Features
- Custom main menu with JSON config (`config/skd_menu.json`)
- Background types: panorama, image, solid color, animated frames
- Button position customization for all vanilla buttons
- Hide unwanted buttons
- Custom buttons with actions (command, open screen, URL, quit)
- Image overlays with configurable position and scale
- NeoForge 26.2 / Minecraft 26.2
- Client-side only---

## [1.2.1] - 2026-08-05

### Change

- **Recompilado contra NeoForge `26.2.0.37-beta`**: bump de `neo_version` en `gradle.properties` (`26.2.0.32-beta` -> `26.2.0.37-beta`). Verificado con `runServer` (arranque sin errores).

## [angelog — SKD Menu

## 1.2.0 (2026-08-03)

### Features
- Instalación automática del theme de la carga temprana (early display) de NeoForge: en el primer arranque el mod escribe `config/fml/theme-skd.json` + sprites (fondo, banner, barra blanca con borde) y configura `config/fml.toml` (early window activo, theme `skd`, ventana 16:9). El theme se aplica desde el 2º arranque (el early display carga antes que los mods).

## 1.1.0 (2026-08-03)

### Features
- Pantalla de carga personalizada: se sustituye el loading de Minecraft (Mojang) por una pantalla de marca configurada desde `config/skd_menu/loading.json` — fondo estático (misma imagen que el menú, configurable, con soporte de URL), banner arriba a la izquierda y logo del mod arriba a la derecha (ambos ocultables), y barra de progreso propia.
- Barra de progreso propia: marco ornamentado (`bar_track`) con relleno degradado violeta→magenta dibujado *detrás* del marco (solo se ve a través de la ranura transparente), recortado según el progreso y con glow opcional.
- Theme para la carga temprana de NeoForge (early display): fondo, banner y barra de progreso blanca con borde vía `config/fml/theme-*.json` + sprites.

### Changes
- Nueva config `config/skd_menu/loading.json` (fondo, banner, logo, barra con posición/tamaño/colores).
- Imágenes sin uso retiradas (icono duplicado y frames de animación de fondo sin uso).

## 1.0.2 (2026-08-02)

### Refactor
- Clases `SKDMenu` → `SkdMenu` y `SKDMenuClient` → `SkdMenuClient` para cumplir la convención de nomenclatura del proyecto. Sin cambios de config ni de gameplay.

## 1.0.1 (2026-07-30)

### Changes
- Adjusted default button layout (Options, Quit, Friends, Mods repositioned) and restored `buttons.globalImage` to the bundled button texture (Options' one-off custom image URL removed)

## 1.0.0 (2026-07-30)

First stable release. New default configuration: fixed layout with percentage-based positions for singleplayer/multiplayer/options/quit/friends/mods, realms/language/accessibility hidden, and a custom image on the Options button.

## 0.0.0-beta.15 (2026-07-30)

### Fix
- Fixed HTTP(S) image URLs never actually applying to buttons/backgrounds/logos: the async download callback was registering the GPU texture off the render thread, which silently fails (wrong GL context). Texture registration now runs on the render thread.

### Features
- `hideText` on `buttons.defaults`/`buttons.custom`: hides the button's label, showing only its image
- Buttons with a custom image now react to hover/focus (translucent highlight) and disabled state (darken), matching vanilla button feedback — previously a custom image looked static regardless of mouse state
- New default button layout and images: fixed positions/sizes for singleplayer, multiplayer, options, quit, friends, mods (percentage-based, matching a reference in-game layout); realms/language/accessibility hidden by default; `buttons.globalImage` now defaults to a bundled button texture (`button_default.png`)

## 0.0.0-beta.14 (2026-07-29)

### Fix
- Fixed a client crash (`IllegalArgumentException: Scissor ... is out of bounds`) that could happen with `buttonAnimation.type: "slide_right"` (the default) when a button's configured width is too narrow for its label. Minecraft auto-scrolls text that doesn't fit a button, and if that button is also positioned off the left edge of the screen (as it briefly is during the slide-in animation), the resulting clipping rectangle went negative, which this Minecraft version rejects outright instead of clamping. The slide animation now never pushes a button's X below 0. Also enforced a 20px minimum button width (`buttons.defaults[].width`, `buttons.custom[].width`) as a second safety net.

## 0.0.0-beta.13 (2026-07-29)

### Changes
- **Breaking**: `x`/`y` fields (logos, title, image overlays, default buttons, custom buttons) are now a **percentage (0-100)** of the current window width/height instead of pixels. A fixed position now scales proportionally when the window is resized, instead of staying at a fixed pixel that ends up out of place at a different window size. `-1`/`-999` sentinel values ("automatic"/"hidden") are unchanged. `width`/`height` fields remain in pixels.
- Added `width` to `buttons.defaults` (pixels, `-1` = automatic default width per button)

## 0.0.0-beta.12 (2026-07-29)

### Fix
- Default buttons (`buttons.defaults`) no longer depend on the game's language to be identified. Previously they were matched by comparing the vanilla button's *translated* text against an English substring (e.g. `"singleplayer"`), which silently failed in any non-English locale. Now the mod hides every vanilla title-screen button by class (`Button`/`SpriteIconButton`) regardless of text, and builds its own replacement buttons using Minecraft's own translation keys (`menu.singleplayer`, `menu.multiplayer`, `menu.online`, `menu.options`, `menu.quit`, `gui.friends.open`, `options.language`, `accessibility.onboarding.accessibility.button`, `fml.menu.mods`) and the exact vanilla actions, so labels stay correctly localized and positioning/hiding/custom images work in any language

### Changes
- Added `friends` as a 9th recognized default button ID; dropped the dev-only `tw` badge (only ever shown when running from an IDE, never in a real build) from the recognized ID list — no longer needed since it's never present for players
- `realms` is no longer hidden by default (the overlap bug that caused this in beta.11 no longer exists now that vanilla buttons are always fully replaced)

## 0.0.0-beta.11 (2026-07-29)

### Features
- Fixed single background image with a smooth zoom ("breathing") effect, replacing the rotating-frame background as the default (`background.type: "image"`, `background.image.effect`)
- Aspect-ratio preserving `cover` fit for the background image (`background.image.fit`), avoiding distortion on small/uncommon window sizes
- Two fixed corner logos, independently configurable (`logos.topLeft`, `logos.topRight`)
- Image references (background, logos, title, overlays, button images) now support 3 sources: mod-bundled asset, local file path, or `http(s)://` URL (`TextureResolver`)
- `buttons.defaults` is now pre-populated with all 8 recognized button IDs (`singleplayer`, `multiplayer`, `realms`, `options`, `quit`, `language`, `accessibility`, `mods`), each defaulting to automatic positioning (`x`/`y`: `-1`) and `hide: false`
- Per-button custom image (`buttons.defaults[].image`, `buttons.custom[].image`) and a generic fallback image for all buttons (`buttons.globalImage`)
- New `docs/CONFIG.md` with the full config reference

### Changes
- Custom buttons (`buttons.custom`) without both `x` and `y` explicitly defined are now hidden (not created), instead of auto-stacking below the default buttons
- New default images: fixed background, top-left logo, and top-right logo (AI-generated)
- Center title is now hidden by default (`title.type: "hidden"`) instead of showing a leftover placeholder image
- Recognized default button IDs now include `realms` and `tw` (a NeoForge dev/test badge); both are hidden by default, fixing an overlap where these untracked vanilla widgets sat on top of the repositioned Multiplayer/Realms buttons

## 0.0.0-beta.10 (2026-07-27)

### Features
- New default background images: Codex epic landscape, dragon storm, ancient library

## 0.0.0-beta.9 (2026-07-27)

### Features
- Custom Stalking Dragons logo as default title image
- Title image animated zoom/pulse effect (`title.animated`, `animRange`, `animSpeed`)
- Graphify knowledge graph generated

## 0.0.0-beta.8 (2026-07-27)

### Features
- Title system: `type` can be `"image"`, `"vanilla"`, or `"hidden"`. Default: custom image with dragon logo at top-left
- Image overlays now support `enabled` flag and auto top-right positioning (x=-1, y=-1)
- Button system restructured: `buttons.defaults` list with per-button hide/position, custom buttons auto-place below defaults

## 0.0.0-beta.7 (2026-07-27)

### Changes
- Configs reorganizados: `config/skd_menu/menu.json` + `config/skd_menu/menu-common.toml`
- Template `neoforge.mods.toml` con descripción real, autores y créditos
- Añadido `temp/` y `graphify-out/`
- Audit items marcados como completados

## 0.0.0-beta.6 (2026-07-27)

### Fix
- Crash on launch: `extractPanorama` method doesn't exist on `TitleScreen`. Removed injection, now cancels `extractRenderState` directly instead.

## 0.0.0-beta.5 (2026-07-27)

### Fix
- Corrected `blit()` UV coordinates for `GuiGraphicsExtractor` (new 26.2 API uses normalized float UV 0.0–1.0, not pixel coords)

## 0.0.0-beta.4 (2026-07-27)

### Features
- Default animated background with 3 AI-generated fantasy images (cycling every 8s)
- Custom panorama config structure

## 0.0.0-beta.3 (2026-07-27)

### Features
- Custom 360° panorama: 6-image cube panorama (`background.type: "custom_panorama"`)
- Button slide-right animation (`buttonAnimation.type: "slide_right"`)
- External image loading for panorama faces and backgrounds

### Changes
- Config renamed from `skd_menu_menu.json` to `skd_menu.json`

## 0.0.0-beta.2 (2026-07-27)

### Fix
- NeoForge dependency changed from 26.2.0.35-beta to 26.2.0.32-beta for compatibility

## 0.0.0-beta.1 (2026-07-27)

### Features
- Custom main menu with JSON config (`config/skd_menu.json`)
- Background types: panorama, image, solid color, animated frames
- Button position customization for all vanilla buttons
- Hide unwanted buttons
- Custom buttons with actions (command, open screen, URL, quit)
- Image overlays with configurable position and scale
- NeoForge 26.2 / Minecraft 26.2
- Client-side only
