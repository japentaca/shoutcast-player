# Política de Privacidad — Shoutcast Player

Última actualización: 12 de junio de 2026

## 1. Identidad del responsable

Shoutcast Player (en adelante, "la App") es una aplicación móvil desarrollada por **[Nombre o empresa del desarrollador]** (en adelante, "el Desarrollador"), con domicilio en **[Tu dirección]** y correo de contacto **[tu-email@dominio.com]**.

## 2. Datos que NO recopilamos

Shoutcast Player NO recopila, almacena en servidores propios, ni comparte con terceros:

- Datos personales identificables (nombre, correo electrónico, teléfono, dirección postal).
- Ubicación del dispositivo.
- Identificadores publicitarios o de seguimiento.
- Datos de uso, analítica o telemetría.
- Contactos, calendario, fotos, micrófono, cámara u otros sensores del dispositivo.
- Listado de aplicaciones instaladas u otra información del sistema.

No se utilizan servicios de analítica (Google Analytics, Firebase, etc.), redes publicitarias, crash reporting remoto, ni SDKs de seguimiento o perfilado.

## 3. Datos que la App maneja (exclusivamente en el dispositivo)

Toda la información que la App utiliza permanece exclusivamente en tu dispositivo y se elimina al desinstalarla:

- **Favoritos y lista negra**: nombre, URL e icono de las emisoras que tú marcas. Se guardan en una base de datos SQLite local gestionada con Room.
- **Última emisora reproducida**: para reanudar la reproducción al reabrir la App. Se guarda en DataStore local.
- **Caché en memoria**: listado de emisoras y categorías obtenido de la API pública Radio Browser. Se conserva únicamente mientras la App está en uso.

Estos datos **nunca salen de tu dispositivo** y no se sincronizan con ningún servidor.

## 4. Conexiones a internet

La App realiza las siguientes conexiones a internet, todas necesarias para su funcionamiento:

- **Radio Browser API** (`https://www.radio-browser.info/`): servicio público y gratuito que provee el listado de emisoras, categorías y metadatos. Las peticiones se realizan de forma anónima; no se transmiten datos personales ni identificadores de usuario.
- **Servidores de streaming de las emisoras**: la App se conecta directamente a la URL de audio de la emisora que elijas reproducir. Cada operador de radio puede registrar la dirección IP del cliente como parte del funcionamiento habitual de cualquier streaming público por HTTP/HTTPS.

## 5. Reproducción en segundo plano

La App utiliza un servicio en primer plano (Foreground Service) para mantener la reproducción de audio cuando no está en primer plano. Este servicio se detiene automáticamente al pausar, detener la reproducción o cerrar la App.

## 6. Permisos del sistema

La App solicita los siguientes permisos, todos ellos relacionados con su funcionalidad:

- **INTERNET**: necesario para consultar la API de emisoras y reproducir audio en streaming.
- **FOREGROUND_SERVICE** y **FOREGROUND_SERVICE_MEDIA_PLAYBACK**: para reproducir audio en segundo plano (Android 8.0+ y Android 14+ respectivamente).
- **POST_NOTIFICATIONS**: para mostrar los controles de reproducción en la notificación del sistema (Android 13+). Es un permiso opcional; si no se concede, la App sigue funcionando sin notificación persistente.

La App **no** solicita permisos de ubicación, contactos, almacenamiento externo, cámara, micrófono, SMS ni teléfono.

## 7. Servicios de terceros

La App no integra SDKs publicitarios, de analítica ni de seguimiento. La única comunicación con servicios externos es la descrita en la sección 4. Cada emisora de radio se rige por la política de privacidad de su operador; al reproducir una emisora, te vinculas a su servidor bajo sus propios términos.

## 8. Menores de edad

La App está dirigida a público general y no está diseñada para recopilar datos de menores de edad. Dado que la App no recopila datos personales, esta distinción es en gran medida académica, pero se respeta el principio de protección reforzada de menores.

## 9. Seguridad

Los datos almacenados localmente en el dispositivo (favoritos, lista negra, última emisora) están protegidos por el sandbox de Android y solo son accesibles por la propia App. La App no transmite estos datos a ningún servidor.

## 10. Cambios a esta política

Si se introducen cambios materiales (por ejemplo, añadir una funcionalidad que sí recopile datos), se actualizará esta política y se modificará la fecha de "Última actualización". El uso continuado de la App tras la publicación de los cambios constituye la aceptación de los mismos. Se recomienda revisar esta página periódicamente.

## 11. Tus derechos

Dependiendo de tu jurisdicción (por ejemplo, RGPD en la UE/EEE, LGPD en Brasil, CCPA en California, Ley 1581 de 2012 en Colombia), puedes tener derechos de acceso, rectificación, supresión, portabilidad y oposición. Como la App no recopila datos personales en servidores propios, el ejercicio de estos derechos se reduce, en la práctica, a:

- Eliminar todos los datos locales desinstalando la App.
- Solicitar información adicional por correo electrónico al Desarrollador.

## 12. Contacto

Para cualquier consulta sobre esta política o sobre el tratamiento de datos, puedes escribir a: **[tu-email@dominio.com]**.
