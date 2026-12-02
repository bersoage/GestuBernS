# GestuBernS

Gestos multitáctiles para todo el celular, hechos para reemplazar a **GMD Gesture Control**
(abandonada en 2018 y cada vez más rota con cada Android nuevo).

Pensada para Android 10 a 17, probada contra HyperOS.

## Cómo funciona

- **Motor:** lee los toques crudos del kernel (`/dev/input/eventN`) con **root** (Magisk, KernelSU, APatch)
  o con **Shizuku**, usando el `cat` del propio sistema. Nada de binarios de 32 bits.
- **Reconocedor propio:** deslizar con 2 a 5 dedos en 8 direcciones, pellizcar, separar, girar,
  toque, doble toque y mantener apretado. Respeta la rotación de la pantalla.
- **Acciones:** las ejecuta un servicio de accesibilidad (atrás, inicio, recientes, notificaciones,
  captura, abrir apps, app anterior, linterna, multimedia, WiFi/Bluetooth/datos, comandos de shell, Tasker…).

## Instalar

Bajá el último `GestuBernS.apk` de [Releases](../../releases/latest). Después se actualiza sola.

## Plan

- **v0.1:** motor root/Shizuku, gestos multitáctiles, acciones, backup, autoarranque, actualizador, temas.
- **v0.2:** bordes y zonas de inicio, excepciones y acciones por app, app anterior/siguiente con animación.
- **v0.3:** launchpad completo (como el de GMD).
- **v0.4:** gestos dibujados (letras/formas) y "consumir toques".

## Compilar

Cada push a `main` compila en GitHub Actions y publica la beta en Releases.
