# Neobanco 1.1.1

- **Dinero más seguro:** ninguna pantalla acepta montos negativos, cero ni texto, y los centavos siempre cuadran.
- **Tarjeta congelada:** ya no puede enviar dinero hasta que la desbloquees.
- **Historial completo:** cada envío, recibo y recarga aparece en «Últimas Transacciones» de la tarjeta, que antes salía
  vacía. El gráfico muestra solo lo gastado y llega
  hasta hoy.
- **Transferir a Tarjetas** desde el inicio funciona: ahora se elige la tarjeta (antes siempre fallaba).
- **Límite de envío diario:** el que pones en Perfil ya se respeta.
- Una meta no deja retirar más de lo que tiene, y el premio de un canje es siempre el de la lista.
- Los botones «Seguros» y «Subscripción» llevan a su pantalla.
- Los datos de ejemplo son de una persona inventada.

# Neobanco 1.1.0

- **Ya no se cierra al abrir:** la app Android ahora es la misma web de Neobanco (`frontend/`) empaquetada dentro del
  APK y abierta en un WebView, como Ahorro Familiar y Trophy Truck. Funciona sin internet: los datos se guardan solo en
  este teléfono y cualquier dirección externa se bloquea. Si el motor del WebView se cae por falta de memoria, la app se
  vuelve a abrir en vez de cerrarse.
- **Más ligera:** se quitan las pantallas nativas en Compose y el permiso de internet, que ya no se usan.
