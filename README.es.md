<p align="center">
  <img src="docs/banner.png" alt="GestuBernS: gestos multitáctiles para todo el teléfono" width="100%">
</p>

<p align="center">
  <a href="../../releases/latest"><img alt="Última beta" src="https://img.shields.io/github/v/release/bersoage/GestuBernS?label=%C3%BAltima%20beta&color=FFA70A&style=for-the-badge"></a>
  <a href="../../releases"><img alt="Descargas" src="https://img.shields.io/github/downloads/bersoage/GestuBernS/total?label=descargas&color=FFC107&style=for-the-badge"></a>
  <a href="../../actions/workflows/build.yml"><img alt="Compilación" src="https://img.shields.io/github/actions/workflow/status/bersoage/GestuBernS/build.yml?branch=main&label=compilaci%C3%B3n&style=for-the-badge"></a>
  <img alt="Android 10 a 17" src="https://img.shields.io/badge/Android-10%20a%2017-3DDC84?style=for-the-badge&logo=android&logoColor=white">
</p>

<p align="center">
  <a href="../../releases/latest/download/GestuBernS.apk"><b>⬇️ Descargar GestuBernS.apk</b></a>
</p>

<p align="center"><a href="README.md">English</a> · <b>Español</b></p>

---

**GestuBernS** controla todo el teléfono con gestos de varios dedos: deslizas con 3 dedos para volver atrás,
pellizcas con 4 para ir al inicio, haces un toque con 4 para encender la linterna, o deslizas desde un borde para abrir WhatsApp.
Funciona **en todas las apps**.

Nació para reemplazar a **GMD Gesture Control**, que quedó abandonada en 2018 y se rompe un poco más con cada
Android nuevo (binarios de 32 bits, permisos viejos, `targetSdk 25`). GestuBernS está hecha de cero, con código moderno de
64 bits, y pensada para **HyperOS** y Android 16/17.

## 📸 Así se ve

<p align="center">
  <img src="docs/capturas/gestos.png" width="19%" alt="Tus gestos">
  <img src="docs/capturas/editor.png" width="19%" alt="Editor de gesto">
  <img src="docs/capturas/launchpad.png" width="19%" alt="Launchpad flotante con la franja de Q'app">
  <img src="docs/capturas/estado.png" width="19%" alt="Estado">
  <img src="docs/capturas/ajustes.png" width="19%" alt="Ajustes">
</p>
<p align="center"><sub>Tus gestos · Editor con vista previa · Launchpad con la franja de Q'app · Estado · Ajustes</sub></p>

## 🌍 En 13 idiomas
English, Español, Português (Brasil), 简体中文, 日本語, 한국어, Deutsch, Français, Italiano, Русский, Türkçe, Bahasa Indonesia e हिन्दी. Sigue el idioma del teléfono, o elige uno en **Ajustes › Idioma**: busca el ícono de traducción (dos globos, 文 y A), así lo encuentras aunque los menús estén en un idioma que no entiendes. ¿Encontraste una traducción mala? Toca **¿Error de traducción?** en Ajustes, o [abre un issue](https://github.com/bersoage/GestuBernS/issues).

## ✨ Qué hace

| | |
|---|---|
| 🖐️ **Gestos de 1 a 5 dedos** | Deslizar en 8 direcciones, pellizcar, separar, girar, toque, doble y triple toque, y mantener presionado. |
| 📍 **Áreas y bordes** | Que el gesto cuente solo si empieza en un borde o en una mitad de la pantalla. |
| ⚡ **Inmediato o al soltar** | Ejecutar apenas se reconoce, sin esperar a levantar los dedos. |
| 📱 **Acciones por app** | El mismo gesto hace otra cosa (o nada) según la app abierta. |
| 🏠 **Dónde funciona** | Pantalla de inicio, apps, panel de notificaciones y pantalla bloqueada; con o sin teclado. |
| 🎯 **33 acciones** | Atrás, inicio, recientes, notificaciones, captura, bloquear, abrir apps, accesos directos, launchpad, app anterior, cerrar la app, multimedia, linterna, WiFi, Bluetooth, datos, rotación, No molestar, páginas web, búsquedas, teclas, comandos de shell y Tasker. |
| 🚀 **Launchpad flotante** | Ventana con tus apps recientes, carpetas, accesos directos y acciones, con columnas, filas, tamaños, posición y colores a gusto. |
| 🎨 **Temas** | Vidrio ahumado (el de fábrica), claro, azul noche, gris carbón, negro OLED o según el sistema; 8 colores de resaltado, uno propio o Material You. |
| 🪟 **Pantalla dividida** | Un gesto para partir la pantalla en dos apps, con plan B por el atajo de teclado del sistema cuando el teléfono no lo deja. |
| 💾 **Backup** | Copia automática en `Descargas/GestuBernS`, exportar/importar y respaldo en tu cuenta de Google: sobrevive a un formateo. |
| 🔄 **Se actualiza sola** | Busca betas nuevas en GitHub y, con root o Shizuku, las instala sin preguntar. |
| 🛡️ **Se mantiene viva** | Se reactiva sola si HyperOS la mata y al reiniciar el teléfono. |

## ❄️ Mejor con Q'app

GestuBernS y **[Q'app (QuarentenApp)](https://github.com/bersoage/QarentenApp)** son apps separadas, del mismo autor,
que juntas cambian cómo usas el teléfono:

- **Q'app** congela las apps que casi no usas: no gastan batería ni memoria, no escuchan el micrófono,
  no leen la pantalla ni te llenan de publicidad, ofertas o mensajes molestos.
- **GestuBernS** te las abre en el momento en que las necesitas, con un gesto o desde el **launchpad**,
  que funciona como un launcher a mano en cualquier pantalla.

Cómo trabajan juntas:

- **Grupos por gesto:** elige *Acción → Grupo de Q'app* y un gesto te descongela y abre todo un grupo (Bancos, Juegos, Trabajo…).
- **Franja de Q'app en el launchpad:** abajo de todo, con los íconos de tus grupos (los mismos íconos pastel de Q'app). Un toque y el grupo se abre.
- **Sincronización:** importa los grupos desde la pestaña Launchpad o desde un backup de Q'app. Con root se actualizan solos cada vez que abres el launchpad, y siempre quedan en orden alfabético.

Tener 100 apps instaladas, pero ninguna molestando de fondo. Las dos son gratis y sin anuncios.

<p align="center"><a href="https://github.com/bersoage/QarentenApp/releases/latest"><b>⬇️ Conseguir Q'app</b></a></p>

## 🔐 Root, Shizuku o accesibilidad

GestuBernS lee los toques crudos de la pantalla (`/dev/input`) con el `cat` del propio sistema, sin binarios raros.
Para eso necesita **root** o **Shizuku**. Eliges cómo corre el servicio en *Ajustes → Motor → Modo del servicio*:

| Lo que tienes | Gestos de varios dedos en cualquier lado | Gestos de 1 dedo desde los bordes | Cómo corre |
|---|:---:|:---:|---|
| **Root** (Magisk, KernelSU, APatch) | ✅ | ✅ | Sin accesibilidad, como GMD (notificación fija), o con accesibilidad |
| **Shizuku** | ✅ | ✅ | Igual que con root. Después de cada reinicio hay que volver a iniciar Shizuku |
| **Solo accesibilidad** | ❌ | ✅ | Tiras invisibles en los bordes |

> Sin root ni Shizuku no hay forma de leer gestos de varios dedos en toda la pantalla sin bloquear los toques de las apps.
> Es un límite de Android, no de la app.

## 🚀 Instalar

1. Descarga **[GestuBernS.apk](../../releases/latest/download/GestuBernS.apk)** desde el teléfono e instálalo.
2. Ábrelo y dale permiso de **root** (o de **Shizuku**) cuando lo pida.
3. En **Estado**, toca **Arrancar** (sin accesibilidad) o **Usar accesibilidad**.
4. En **Gestos**, toca **NUEVO** y elige la acción, el movimiento y los dedos.
5. Prueba el gesto y mira **"Último gesto"** en la pestaña Estado.

De ahí en más, las actualizaciones llegan solas.

### 📲 En Xiaomi / HyperOS

En **Estado** hay botones directos para cada uno de estos ajustes:

- **Inicio automático:** activado.
- **Batería:** *Sin restricciones*.
- **Otros permisos:** *Mostrar ventanas emergentes en segundo plano*, para abrir apps con gestos.
- Si usas **3 dedos ↓**, desactiva la captura con 3 dedos en *Ajustes → Ajustes adicionales → Atajos de gestos*.
- Si Android no te deja activar la accesibilidad: *Info de la app → ⋮ → Permitir ajustes restringidos*.

## 🗺️ Lo que viene

- [x] Motor con root/Shizuku, gestos multitáctiles, acciones, backup, actualizador y temas
- [x] Editor de gestos como GMD: áreas y bordes, acciones por app, inmediato o al soltar
- [x] Modo sin accesibilidad (como GMD) y tiras de borde sin root
- [x] **Launchpad** flotante: carpetas, recientes, secciones, accesos directos, tamaños, posiciones, colores y transparencia
- [x] Íconos dibujados para cada gesto y cada acción, triple toque
- [x] 13 idiomas, con selector en Ajustes
- [ ] App anterior/siguiente con animación
- [ ] Gestos **dibujados** (letras y formas)
- [ ] **Transferencia táctil**: que la app de abajo no reciba el gesto (root)
- [ ] Importar la configuración de GMD

## 🛠️ Para desarrolladores

- Kotlin + Jetpack Compose, `minSdk 29`, `targetSdk 35`.
- `app/src/main/java/app/gestuberns/engine/`: el motor (lectura de `input_event`, protocolo multitáctil A/B y
  reconocedor de gestos), en Kotlin puro y con tests (`app/src/test`).
- `service/`: el cerebro común (`Brain`), el servicio en primer plano (`EngineService`) y el de accesibilidad (`GestuService`).
- Cada push a `main` corre los tests, compila y publica la beta en **Releases** (`.github/workflows/build.yml`).
  Si algo falla, se publica el registro de errores.

```bash
gradle :app:testReleaseUnitTest :app:assembleRelease
```

## 💛 Ayuda a que GestuBernS siga creciendo

GestuBernS es gratuito y libre de publicidad. Tu apoyo nos ayuda a mantener el proyecto, incorporar mejoras y desarrollar nuevas funcionalidades.

<p>
  <a href="https://paypal.me/bersoage"><img src="docs/apoyo/paypal.svg" height="44" alt="PayPal"></a>&nbsp;
  <a href="https://cafecito.app/bersoage"><img src="docs/apoyo/cafecito.svg" height="44" alt="Cafecito"></a>
</p>

**PayPal:** desde cualquier país, con tarjeta o cuenta PayPal · **Cafecito:** desde Argentina, con Mercado Pago

<p align="center">
  <img src="docs/icon.png" width="96" alt="Ícono de GestuBernS"><br>
  <sub>Hecha para no depender más de un fantasma de 2018.</sub>
</p>
