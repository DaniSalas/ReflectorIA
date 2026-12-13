# ReflectorAI

## Primera version operativa

- El chat de texto guarda su historial en Room, localmente en el dispositivo.
- La conversacion por voz se inicia desde Chat y muestra una notificacion persistente; se puede detener desde la app o desde la notificacion.
- La frase de activacion se configura en Ajustes.
- La indexacion se inicia manualmente en Ajustes y solo lee las fuentes para las que Android haya concedido permiso. Guarda nombres de contactos, contenido de SMS, nombres de apps y metadatos de fotos/videos; no copia los archivos multimedia. El indice se puede borrar desde Ajustes.

Android y las tiendas pueden restringir permisos de SMS y de visibilidad de apps. La escucha en segundo plano necesita un servicio de reconocimiento de voz disponible y permisos de microfono/notificaciones. El reconocimiento depende del motor instalado y puede procesar audio fuera del dispositivo segun su configuracion.

Las respuestas conversacionales actuales se generan localmente con plantillas; esta version todavia no se conecta a un proveedor de modelos generativos ni envia datos a un servicio remoto.
