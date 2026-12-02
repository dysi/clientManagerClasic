# Estado de cuenta en la consulta de licencia v2

`POST /api/v2/clients/license?username=...&companyId=...` conserva su autenticación Bearer, la validación del propietario y el cuerpo JSON de metadatos opcionales (puede ser `{}`). La v1 no cambia. La respuesta v2 conserva la licencia y sus estados efectivos y agrega:

```json
{
  "estadoCuenta": {
    "saldoDisponible": true,
    "saldo": 12500.50,
    "deuda": 12500.50,
    "tieneDeuda": true,
    "moneda": "ARS",
    "saldoActualizadoEn": "2026-11-16T09:30:00",
    "pagosPendientes": 1,
    "bloqueoForzado": false,
    "diasHastaBloqueo": 10,
    "color": "AZUL",
    "etiqueta": "En proceso de revisión",
    "mensaje": "Tenés deuda informada y un pago pendiente de aprobación. La presentación del pago no cancela el saldo ni habilita automáticamente la licencia."
  },
  "mensajes": []
}
```

`mensajes` es un array reservado para avisos futuros. Cada elemento tendrá `mensaje` (texto plano) y `nivel` (`info`, `warning` o `error`). Actualmente se devuelve siempre vacío: no se generan anuncios ni se infieren avisos de pagos rechazados.

## Fuentes y prioridades

La deuda proviene de la fotografía vigente de `ClientAccountBalance`, igual que en el portal: saldo positivo significa deuda y saldo negativo significa saldo a favor. No se crean saldos cero ni se restan pagos pendientes. Si no existe saldo, `saldo`, `deuda`, `tieneDeuda`, `moneda` y `saldoActualizadoEn` son nulos y `saldoDisponible` es falso.

Los pagos pendientes se cuentan para el mismo cliente, con estado `PENDIENTE` y sin baja lógica. No se cuentan pagos de otro cliente ni aprobados, rechazados o anulados. La consulta es agregada en base de datos y no carga el listado de pagos.

Se utiliza el primer estado y la fecha efectiva que ya resuelve `LicenseExtensionService`, incluidas sus extensiones temporales. La comparación por día usa `portal.review.time-zone`, cuya configuración ya existe; no se agrega una propiedad.

| Condición | Color |
| --- | --- |
| Deuda y pagos pendientes | AZUL, con prioridad |
| Bloqueo forzado, sin el caso anterior | ROJO |
| Saldo o fecha ausentes | AMARILLO, sin información completa |
| Deuda y fecha al plazo configurado o menos, incluidas vencidas | ROJO |
| Deuda y fecha a más del plazo configurado | AMARILLO |
| Sin deuda y fecha al plazo configurado o menos, incluidas vencidas | AMARILLO |
| Sin deuda y fecha a más del plazo configurado | VERDE |

La situación informativa no modifica bloqueos, extensiones, importes, aprobaciones ni saldo. El azul no garantiza la aprobación de un pago ni habilita la licencia; un bloqueo forzado se informa en el mensaje aun cuando el indicador sea azul.

## Despliegue y comprobación

Actualizar ClientManager antes que Angrybox. Angrybox actualizado utiliza exclusivamente la consulta v2; no reintenta con v1 ante un error. Versiones anteriores de Angrybox pueden continuar usando v1.

Comprobar cada fila de la matriz, especialmente el umbral configurado exacto, fecha vencida, bloqueo forzado, saldo ausente y saldo a favor. Agregar pagos propios y ajenos en los distintos estados y verificar el conteo. Comparar v1 y v2, y rechazar un `username` distinto del principal. Las verificaciones con H2 aislada no sustituyen la validación sobre MySQL; este cambio no modifica el esquema.

## Certificado de extensión y aviso superior

v2 agrega el objeto opcional `certificadoExtension` con `activo` (boolean), `origen` (`PAYMENT` o `CLIENT_REQUEST`), `inicio` y `vencimiento` (epoch en milisegundos) y `pagoPendiente` (boolean del pago asociado, no del contador global). Sin certificado, activo y pagoPendiente son false y los demás campos son null. La vigencia respeta inicio inclusivo, vencimiento exclusivo y anulación lógica.

Angrybox oculta únicamente la advertencia por proximidad de fecha cuando el certificado está activo, su origen es PAYMENT y su pago asociado sigue PENDIENTE. Las solicitudes CLIENT_REQUEST conservan el aviso. Se mantienen los bloqueos y avisos por límite de movimientos. Los metadatos no modifican la habilitación ni la proyección existente de lockDate. La situación de cuenta y su indicador conservan sus reglas.

El consumidor comprueba localmente el vencimiento y vincula la fotografía a la conexión consultada. Al vencer, la siguiente carga de página invalida el aviso en sesión; no se actualiza una página ya abierta. Aprobación, rechazo o anulación se conocen en la próxima consulta exitosa a ClientManager. Si la consulta falla, se elimina la supresión; sin metadatos o después de reiniciar Angrybox se mantiene el aviso habitual hasta una consulta válida.

La ampliación es aditiva: Gson ignora estos campos en DTO anteriores. Desplegar ClientManager y luego Angrybox; no requiere migración de base ni modifica v1.

## Anticipación centralizada del aviso

En /parameters → Configuración de alertas, un administrador edita los días de anticipación del aviso superior. Valor inicial y predeterminado: 10. Se admite cero para no anticiparlo; no se admiten negativos ni null. Se persiste con auditoría en alert_configuration, mediante la migración Liquibase 20261202-01-configuracion-alertas.sql. La migración no modifica pagos ni licencias.

v2 agrega el campo opcional licenciaAvisoVencimientoDias (entero). Angrybox actualizado prioriza un valor remoto no negativo; si falta o es null o negativo, usa general.properties (licenciaAvisoVencimientoDias), cuyo valor predeterminado es 10. Los valores locales explícitos se conservan como respaldo y siguen visibles en Soporte. La fotografía remota se renueva en cada consulta de licencia, no al editar el parámetro ni en tiempo real. Una consulta fallida o una modificación manual de licencia descarta la fotografía remota y vuelve al respaldo local.

La ampliación es aditiva y los DTO anteriores con Gson ignoran el campo. La regla de certificado por pago pendiente conserva prioridad. El indicador de estado de cuenta usa el mismo plazo configurado que se envía en v2. Validar la migración en una copia MySQL antes del despliegue; las pruebas con H2 o mocks no sustituyen esa validación.

El mensaje de estado de cuenta informa la fecha exacta en dd/MM/yyyy y distingue licencia vencida (días transcurridos), vencimiento hoy, mañana y días restantes. Sin deuda y fuera del umbral configurado se informa Al día; por ejemplo, umbral 5 y vencimiento en 7 días. La consulta usa una sola lectura del parámetro para el indicador y el campo v2. Se conservan las prioridades de pago pendiente, bloqueo y datos ausentes.
