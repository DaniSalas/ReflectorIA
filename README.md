# ReflectorAI

## Interfaz y voz

- El chat es conversacional, permite escribir y lee en voz alta las respuestas. En Ajustes se puede elegir entre las voces disponibles del motor TTS instalado; la disponibilidad depende del teléfono y no incluye clonación de voz.
- Al iniciar la escucha, un servicio en primer plano permanece activo y reintenta el reconocimiento ante errores. Se detiene desde Chat o desde la notificacion persistente.
- El idioma inicial sigue al teléfono. En Ajustes se puede elegir automático, catalán, español de México o Argentina, inglés, francés, alemán o coreano. El idioma elegido también se aplica al reconocimiento y a la voz sintetizada.
- Android puede detener o restringir el servicio por permisos revocados, ahorro de batería, reinicio o cierre forzado. El reconocimiento requiere un motor de voz compatible; según ese motor, el audio podría procesarse fuera del dispositivo.

## Datos y limitaciones

- El historial del chat se guarda localmente en Room y se puede borrar.
- La indexación se inicia manualmente en Ajustes y guarda en el dispositivo nombres de contactos y apps, contenido de SMS y metadatos de fotos/videos; no copia los archivos multimedia. El índice se puede borrar.
- Android y las tiendas pueden restringir permisos de SMS y visibilidad de apps.
- El chat usa Gemini Nano en el dispositivo cuando el teléfono lo admite y el modelo está preparado. En Ajustes se puede configurar un endpoint HTTPS compatible con OpenAI (URL, modelo y clave) como respaldo; su uso es opt-in y la clave API se cifra con Android Keystore. Solo se envía el historial reciente del chat si el modelo local no está disponible o el mensaje supera su capacidad; el índice personal no se envía. Se configura un endpoint API externo a la vez.
- ReflectorAI no puede invocar automáticamente todas las aplicaciones de IA instaladas: Android no ofrece una interfaz común para enviarles conversaciones y recuperar respuestas. Solo se pueden integrar apps que expongan una API compatible.
- Las solicitudes de alarma se programan directamente en ReflectorAI después de conceder el acceso a alarmas exactas y las notificaciones. Los eventos se añaden al calendario editable principal después de conceder acceso de lectura y escritura. La app informa del resultado o del permiso que falte.
- La escucha continua depende del servicio de reconocimiento configurado en Android. ReflectorAI reproduce un tono breve al detectar la frase de activación, pero no puede controlar los sonidos propios del reconocedor del sistema.
- El reconocimiento de voz depende del servicio configurado en Android y puede procesar audio fuera del dispositivo.
