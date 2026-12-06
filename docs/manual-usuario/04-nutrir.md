# 4. Nutrir

## 4.1 Abrir Alimentos y consultar existencias

**Dónde:** app → Inicio → **Alimentos**.

La pantalla muestra el stock actual y los últimos movimientos del establecimiento elegido. Desde allí podés **Registrar ingreso**, **Registrar con recibo**, **Registrar egreso**, **Ver todo el stock** o abrir **Recetas con tu stock**.

En **Stock**, filtrá por categoría y elegí el orden que te resulte útil. Cada alimento muestra su unidad y cantidad. **Sin alimentos disponibles** indica que no hay existencias para esa consulta; si elegiste una categoría, probá quitar el filtro.

![Vista de Alimentos desde la app](assets/app-alimentos.png)

## 4.2 Registrar un ingreso manual desde la app

1. En **Alimentos**, tocá **Registrar ingreso**.
2. Confirmá el establecimiento y completá la **Fecha de recepción**. No puede ser futura.
3. Indicá el **Origen del alimento** y si el aporte es **Único** o **Recurrente**.
4. En **Agregar alimento**, buscá en el catálogo y seleccioná el alimento correcto.
5. Ingresá la cantidad. Por defecto la línea usa la unidad del catálogo (kilogramos, litros o unidades); si el alimento lo permite, tocá la unidad junto a la cantidad para elegir otra medida, por ejemplo gramos, unidades («3 papas») o una medida casera como taza o cucharada. Debajo del campo verás la equivalencia que se registrará en stock («≈ 0,6 kg»). Repetí el paso para cada alimento recibido.
6. Agregá comentarios si corresponde y tocá **Registrar ingreso**.
7. Comprobá el resultado en el stock y el historial.

El stock de cada alimento se lleva siempre en la unidad del catálogo: kilogramos, litros o unidades. Si cargás otra medida, el sistema la convierte con equivalencias de referencia (unidad mediana, tazas y cucharas estándar) y guarda tanto lo que ingresaste como el valor convertido. Las medidas disponibles dependen de cada alimento. Bolsas, cajas o paquetes no son medidas: registrá su contenido. Si la cantidad convertida es demasiado chica para registrarse, la línea lo indica y podés elegir otra medida.

El formulario requiere al menos un alimento y cantidades positivas. Si falla la conexión al guardar, revisá el mensaje y el historial antes de iniciar un ingreso nuevo.

![Ingreso manual de alimentos con origen y tipo de aporte](assets/app-ingreso-completo.png)

![Resultado del ingreso: stock y últimos movimientos actualizados](assets/app-ingreso-registrado.png)

## 4.3 Registrar alimentos a partir de un recibo

**Dónde:** app → **Alimentos → Registrar con recibo**.

1. Elegí o tomá una foto legible del recibo. Incluí el documento completo y evitá reflejos o texto cortado.
2. Tocá **Procesar recibo** y esperá el análisis. Podés cancelar si necesitás volver.
3. Revisá la fecha propuesta, el origen, el tipo de aporte y cada línea de alimento.
4. Corregí la coincidencia del catálogo, la cantidad y la medida cuando haga falta. Si el recibo indica la cantidad en gramos, mililitros o unidades y el alimento acepta esa medida, la línea la propone tal como figura en el recibo y muestra su equivalencia. El texto detectado del recibo se muestra como referencia.
5. Marcá cada línea como revisada y agregá o quitá alimentos para que el registro coincida con lo recibido.
6. Tocá **Guardar ingreso** y comprobá el movimiento registrado.

El análisis prepara una propuesta: **no registra automáticamente el ingreso**. La revisión es parte del trabajo. Si el análisis no está disponible, la opción **Cargar manualmente con esta foto** permite continuar la revisión manual cuando la pantalla la ofrece.

Si el servicio no devuelve una propuesta utilizable, continuá con **Cargar manualmente con esta foto**: seleccioná los alimentos del catálogo y completá las cantidades. Aunque el análisis encuentre alimentos, revisá y confirmá cada línea antes de guardar.

![Foto de demostración antes de procesar el recibo](assets/app-recibo-foto.png)

Si la imagen no es válida, resulta demasiado grande o no se puede procesar, elegí otra foto. Si falla el guardado, usá **Reintentar guardado** con ese mismo recibo después de revisar el estado. **Descartar recibo** elimina la preparación de esa carga; confirmalo solo si querés abandonar ese trabajo.

![Ingreso con foto revisado manualmente y listo para guardar](assets/app-recibo-listo.png)

## 4.4 Registrar un egreso

**Dónde:** app → **Alimentos → Registrar egreso**.

1. Comprobá el comedor y completá la **Fecha del egreso**.
2. Indicá el **Destino del egreso**: entrega a familias, cocina, descarte u otro, según corresponda.
3. Seleccioná los alimentos desde el stock disponible; podés filtrar por categoría.
4. Ingresá las cantidades, en la unidad del stock o en otra medida que el alimento permita, y agregá comentarios si hacen falta. El control de disponible usa la equivalencia convertida.
5. Tocá **Registrar egreso**.
6. Revisá el movimiento y el saldo restante en Stock.

No se puede retirar más de lo disponible. El stock puede cambiar mientras otra persona registra un movimiento: si el sistema informa existencias insuficientes, actualizá la consulta y ajustá las cantidades antes de volver a guardar.

![Egreso de alimentos destinado a cocina](assets/app-egreso-completo.png)

## 4.5 Consultar historial y detalle

Abrí **Alimentos → Ver todo** en movimientos.

1. Filtrá por dirección del movimiento, fechas, alimento y las opciones disponibles.
2. Comprobá que la fecha inicial no sea posterior a la final.
3. Abrí un ingreso o egreso para revisar fecha, responsable, comentarios, alimentos, cantidades y unidad. Si una línea se cargó en otra medida, se muestra lo ingresado y, entre paréntesis, lo registrado en stock; por ejemplo «3 unidades (0,6 kg)».
4. Si no encontrás un movimiento, quitá los filtros y comprobá el establecimiento.

No confundas **Historial** de tus cargas en la app con el historial completo de movimientos del comedor: pueden tener alcances diferentes.


![Consulta de los movimientos del comedor desde la app](assets/app-movimientos.png)

![Detalle de un egreso al abrirlo desde el historial de la app](assets/app-movimiento-detalle.png)

## 4.6 Solicitar propuestas de recetas

**Dónde:** app → Inicio → **Alimentos → Planificar comidas → Recetas con tu stock**.

1. Elegí el comedor y verificá sus existencias.
2. En **Propuestas**, completá **¿Cuántos chicos comen hoy?** con un número entero positivo.
3. Elegí el **Tipo de comida**: desayuno, almuerzo, merienda o cena.
4. Tocá **Buscar recetas** y esperá. El formulario informa que la preparación puede tardar unos minutos.
5. Compará las tarjetas de **Propuestas para hoy** y tocá **Ver receta** para abrir el detalle. Consultar una propuesta no modifica el stock.
6. Revisá ingredientes, cantidades, preparación y avisos de **Antes de preparar**. Desplegá **Ver información nutricional** para consultar indicadores y restricciones.
7. Para cambiar la cantidad de chicos o el tipo de comida, tocá **Cambiar** y volvé a buscar. Las propuestas anteriores se conservan y la pantalla avisa si corresponden a los datos anteriores.

Si no hay stock suficiente, el sistema no puede preparar una propuesta viable. Si la generación falla, revisá el mensaje y usá el reintento disponible. Una falta de conexión o un límite temporal no se resuelve creando repetidamente el mismo pedido.

Si aparece **Se alcanzó el límite del servicio de IA** o **El servicio de IA no está disponible**, intentá generar más tarde; podés seguir consultando y reutilizando recetas del historial. Si alcanzaste el límite de solicitudes, esperá antes de volver a generar. El reintento se inicia con **Reintentar**; no se repite automáticamente.

![Aviso de servicio de IA no disponible y reintento explícito](assets/app-recetas-error-ia.png)

Completar la ficha del establecimiento aporta contexto sobre la cocina y la comunidad. El formulario de recetas no pide inventar ingredientes que el comedor no tiene.

![Acceso a recetas desde Planificar comidas en Alimentos](assets/app-alimentos-recetas.png)

![Generación de propuestas para un comedor y una cantidad de chicos](assets/app-recetas-generar.png)

La propuesta puede advertir que no alcanza todos los objetivos. Abrí **Ver receta** y **Ver información nutricional** para revisar los pasos, indicadores y faltantes antes de decidir. El ejemplo de esta guía usa intencionalmente un stock limitado para mostrar ese aviso.

![Tarjetas resumidas para comparar propuestas y abrir su detalle](assets/app-recetas-propuesta.png)

![Detalle con advertencias, ingredientes y pasos de preparación](assets/app-recetas-detalle.png)

![Información nutricional desplegada antes de registrar la preparación](assets/app-recetas-nutricion.png)

## 4.7 Elegir una receta y descontar sus ingredientes

1. Abrí una propuesta con **Ver receta** y tocá **Registrar preparación**.
2. Revisá el diálogo **¿Registrar esta preparación?**, el nombre, la cantidad de chicos y el aviso de descuento de ingredientes.
3. Elegí **Confirmar y descontar stock** únicamente cuando quieras registrar ese consumo.
4. Comprobá la receta elegida, el egreso generado y el nuevo stock.

La confirmación crea una salida de alimentos y descuenta los ingredientes. Solo se puede elegir una propuesta por pedido. Si el stock cambió y no alcanza, revisá las existencias antes de continuar.

![Confirmación del consumo de ingredientes antes de registrar la salida](assets/app-recetas-confirmacion.png)

Si no se conoce el resultado por una falla de conexión, usá **Reintentar confirmación**. Si cambiaste de comedor, volvé al establecimiento indicado por la confirmación pendiente. Evitá registrar además un egreso manual por los mismos ingredientes.

## 4.8 Volver a cocinar una receta anterior

1. En **Recetas → Historial**, buscá una preparación registrada y tocá **Ver receta**. Si hace falta, usá **Actualizar historial** o **Cargar más recetas**.
2. En **Ajustar para hoy**, ingresá **¿Cuántos chicos comen hoy?**.
3. Tocá **Calcular cantidades para hoy** para revisar los ingredientes ajustados.
4. Elegí **Registrar preparación**, revisá la confirmación y tocá **Confirmar y descontar stock**.
5. Comprobá el egreso y el stock actualizado.

La reutilización ajusta una receta existente y vuelve a validar las existencias actuales. Consultar el detalle o previsualizar cantidades todavía no registra un consumo.

![Historial de recetas elegidas del establecimiento](assets/app-recetas-historial.png)

![Detalle de la receta y campo para cambiar la cantidad de chicos](assets/app-recetas-reutilizar.png)

![Previsualización de las cantidades ajustadas antes de volver a cocinar](assets/app-recetas-cantidades.png)

## 4.9 Resolver problemas sin duplicar movimientos

| Situación | Acción recomendada en la aplicación |
|---|---|
| No hay establecimiento elegido | Volvé a Inicio y seleccioná el comedor. |
| Sin conexión | Recuperá conectividad antes de registrar ingresos, egresos o confirmar recetas. |
| Ya no tenés acceso | Pedí a un administrador que revise el vínculo con el comedor. |
| Alimento no disponible en catálogo | Revisá la selección y elegí una entrada válida. |
| Stock insuficiente | Actualizá la consulta y ajustá el egreso o la receta. |
| Recibo con propuesta incorrecta | Corregí las líneas manualmente antes de confirmar. |
| Resultado de guardado incierto | Revisá Historial y usá el reintento del mismo formulario. |
| Servicio de recetas o recibos no disponible | Conservá los datos y seguí la alternativa manual disponible para el ingreso. |

![Error al procesar un recibo y alternativa para continuar con la carga manual](assets/app-recibo-error.png)

## 4.10 Recordatorios de actualización del stock

Android puede solicitar permiso para mostrar notificaciones después de iniciar sesión. Si lo permitís, podés recibir avisos cuando un establecimiento lleva tiempo sin registrar salidas.

Al abrir uno de esos avisos, la app selecciona el establecimiento indicado y abre su stock. Comprobá el comedor, revisá los últimos movimientos y registrá las salidas reales que correspondan. Abrir una notificación no crea un movimiento ni modifica las existencias.

Si no recibís avisos, podés consultar y actualizar la información desde **Alimentos**. La entrega de notificaciones no se verificó con el proveedor externo en esta edición.
