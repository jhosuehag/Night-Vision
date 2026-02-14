# 🌙 Night Vision

**Night Vision** es una aplicación Android nativa diseñada para proteger tu vista y mejorar la experiencia de uso nocturno. A diferencia de las soluciones estándar del sistema, Night Vision utiliza un servicio de overlay para oscurecer la pantalla por debajo del brillo mínimo permitido por hardware y aplicar filtros de luz azul.

## ✨ Características Principales

*   **Dimmer Real**: Aplica una capa oscura sobre todas las aplicaciones para reducir el brillo a niveles ultrabajos.
*   **Filtro Luz Azul**: Protege tus ojos con un filtro ámbar ajustable que reduce la fatiga visual nocturna.
*   **Widget Flotante**: Controla la opacidad y calidez desde cualquier pantalla sin abrir la app principal.
*   **Cero Crash**: Arquitectura robusta basada en `foregroundService` y `Material3` para máxima estabilidad.
*   **Optimización de Batería**: Uso eficiente de recursos gracias a Jetpack Compose y corrutinas de Kotlin.

## 🛠️ Tecnologías Utilizadas

*   **Lenguaje**: [Kotlin](https://kotlinlang.org/)
*   **UI Framework**: [Jetpack Compose](https://developer.android.com/jetpack/compose) + [Material Design 3](https://m3.material.io/)
*   **Arquitectura**: MVVM, Clean Architecture principles.
*   **Servicios**: `ForegroundService` para mantener el overlay activo.
*   **Gestión de Estado**: `SavedStateRegistry`, `Livedata`/`StateFlow`.

## 🚀 Instalación y Uso

1.  Clona este repositorio:
    ```bash
    git clone https://github.com/TU_USUARIO/Night-Vision.git
    ```
2.  Abre el proyecto en **Android Studio**.
3.  Conecta tu dispositivo Android (modo desarrollador activado).
4.  Ejecuta el proyecto (`Shift + F10`).
5.  Otorga los permisos solicitados: **Mostrar sobre otras aplicaciones** y **Modificar ajustes del sistema**.

## 🤝 Contribuciones

Las contribuciones son bienvenidas. Por favor, abre un *issue* para discutir cambios mayores antes de enviar un *pull request*.

## 📄 Licencia

Este proyecto está bajo la Licencia [MIT](LICENSE).

---
Desarrollado con ❤️ por **Jhosue**.
