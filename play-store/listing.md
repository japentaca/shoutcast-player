# Play Store — Listado y respuestas listas para pegar

> Todo en español (Argentina). Para idioma inglés hay que traducirlo, lo pido aparte si hace falta.

---

## 1. Nombre de la app

**Shoutcast Player**

---

## 2. Descripción corta (máx. 80 caracteres)

**Escuchá miles de radios online gratis. Favoritos y audio en segundo plano.**

(75 caracteres, dentro del límite.)

---

## 3. Descripción completa (máx. 4.000 caracteres)

Shoutcast Player te da acceso a miles de emisoras de radio por internet de todo el mundo, de forma gratuita y sin registro. Encontrá tu emisora favorita en segundos y escuchala cuando quieras.

**Características principales**

• **Miles de emisoras:** explorá un directorio abierto de radios de todo el mundo, alimentado por la API pública de Radio Browser.
• **Búsqueda potente:** buscá por nombre, género o etiqueta (rock, jazz, noticias, deportes, etc.).
• **Explorá por categorías:** navegá los estilos organizados para descubrir música nueva.
• **Favoritos:** guardá tus emisoras preferidas y accedé a ellas al instante.
• **Reproducción en segundo plano:** seguí escuchando con la pantalla apagada o mientras usás otras apps.
• **Controles desde la notificación:** pausá, reanudá o detené la reproducción sin abrir la app.
• **Lista negra:** bloqueá emisoras que no funcionan y ocultalas de tus listas.
• **Sin registro, sin publicidad y sin seguimiento.**

**Privacidad**

Shoutcast Player no recopila ni comparte datos personales. Tus favoritos y ajustes se guardan únicamente en tu dispositivo y se eliminan al desinstilar la app.

---

## 4. Formulario de seguridad de datos (Data Safety)

Play Console exige declarar qué datos recopilás y compartís. Como la app **no transmite nada fuera del dispositivo**:

**«Esta app no recopila ni comparte datos de usuario.»** (seleccionar "No" en todo)

- **Datos recopilados:** Ninguno.
- **Datos compartidos:** Ninguno.
- Esto es lo más simple posible y coincide con la política de privacidad: favoritos, lista negra y última emisora se guardan **solo en el dispositivo** (SQLite/DataStore local), no en servidores.

---

## 5. Cuestionario de clasificación de contenido (Content Rating)

Respuestas para obtener una clasificación **"Todos" (3+)** sin problemas:

- Categoría: **Música y audio** (Music & Audio).
- ¿Comparte ubicación? → **No**
- ¿Contenido generado por el usuario? → **No**
- ¿Contenido violento? → **No**
- ¿Contenido sexual? → **No**
- ¿Lenguaje inapropiado? → **No**
- ¿Drogas/alcohol/tabaco? → **No**
- ¿Juegos de apuestas? → **No**
- ¿Compras dentro de la app? → **No**

---

## 6. Público objetivo (Target audience)

- Rango de edad principal: **13 y más** (evitá marcar "menores de 13" para no activar requisitos de protección infantil).
- App dirigida a **público general**.

---

## 7. Declaración de permisos (se pide en el cuestionario)

Justificación de cada permiso que pide la app (para el formulario de permisos sensibles):

- **INTERNET** → consultar el directorio de emisoras y reproducir audio en streaming.
- **FOREGROUND_SERVICE / FOREGROUND_SERVICE_MEDIA_PLAYBACK** → reproducir audio en segundo plano.
- **POST_NOTIFICATIONS** → mostrar los controles de reproducción en la notificación del sistema (opcional; la app funciona sin concederlo).

No se solicitan permisos de ubicación, contactos, cámara, micrófono, SMS ni teléfono.

---

## 8. Checklist general (qué falta)

| Requisito | Estado |
|---|---|
| AAB firmado (`app-release.aab`) | ✅ listo |
| Ícono 512×512 (`play-store/icon-512.png`) | ✅ listo |
| Feature graphic 1024×500 | ✅ listo |
| Screenshots phone (claro/oscuro) | ✅ listos |
| Screenshots tablet | ✅ listos |
| Nombre + descripción corta/larga | ✅ en este archivo |
| Política de privacidad | ⚠️ tiene placeholders `[Nombre]`, `[email]`, `[dirección]` |
| URL pública de la política de privacidad | ⚠️ falta hostear `docs/privacy-policy.html` |
| Datos de contacto del desarrollador (email/web) | ⚠️ falta (se pide en el perfil) |
| Data Safety + Content Rating + Target audience | ✅ respuestas en este archivo |
