# Decisiones del proyecto

## D-001 · Crear el proyecto en Maven

**Fecha:** 19/10 · It. 0 · Acta: 19/10

**Contexto:** Hay que crear el proyecto base del sistema, con aplicación servidor y aplicación cliente.

**Decisión:** Se decide crear el proyecto en Maven siguiendo las instrucciones del PDF, utilizando `pom.xml` y la estructura cliente-servidor.

## D-002 · Estructura Maven multimódulo

**Fecha:** 19/10 · It. 0 · Acta: 19/10 · Issue: #12

**Contexto:** Hay dos aplicaciones, servidor y cliente, en un mismo repositorio.

**Decisión:** `pom` padre `radiodiagnostico` con dos módulos: `servidor` y `cliente`.

**Alternativas:** Dos repositorios; un solo módulo.

**Motivo:** Un `mvn verify` construye todo y las versiones se fijan una vez en el padre.

**Consecuencias:** Cada módulo con su versión; al cambiar la del padre, actualizar `<parent>`.

## D-003 · ¿Una viñeta de «consulta y gestión» es un requisito o son dos?

**Fecha:** 26/10 · It. 0 · Acta: 26/10

**Contexto:** El enunciado tiene varias funcionalidades que agrupan varias acciones (consultar y gestionar). Debemos indicar si estas acciones se van a representar como un único requisito funcional o como varios.

**Decisión:** Vamos a considerar un requisito funcional independiente para cada funcionalidad del usuario, por lo tanto, separamos consulta y gestión.

**Alternativas:** Mantenerlos como un único requisito funcional, aunque agrupe varias acciones.

**Motivo:** Facilitar la identificación de los casos de uso y aplicar la relación 1:1 entre requisitos funcionales y casos de uso.

**Consecuencias:** Los requisitos funcionales se identificarán individualmente. A cada requisito funcional se le asociará un caso de uso y una iteración.

## D-004 · Varios casos de uso por iteración

**Fecha:** 09/11 · It. 0 · Acta: 09/11

**Contexto:** D-003 fija 1 RF = 1 CU. El enunciado recomienda además 1 CU = 1 iteración, pero no lo exige. Con 41 casos de uso, seguir ese 1:1 daría 41 iteraciones, y la práctica se entrega el 15/12.

**Decisión:** Se mantiene 1 RF = 1 CU, pero cada iteración agrupa entre 2 y 4 casos de uso relacionados (mismo actor o misma funcionalidad).

**Alternativas:** 1 CU por iteración.

**Motivo:** La planificación actual cubre los 41 CU en 13 iteraciones de desarrollo, con horas y costes calculados. 41 iteraciones no caben en el plazo.

**Consecuencias:** Cada iteración genera varios CU. Se crea un issue por CU dentro de la iteración, y la estimación RADIT se hace por iteración. Hay que actualizar la consecuencia de D-003 y revisar las fechas de la planificación.

## D-005 · Un módulo Maven por iteración

**Fecha:** 09/11 · It. 0 · Acta: 09/11

**Contexto:** D-002 definió dos módulos (`servidor` y `cliente`), pero el enunciado pide que cada iteración genere un componente, es decir, un módulo Maven.

**Decisión:** Cada iteración genera su propio módulo Maven bajo el `pom` padre `radiodiagnostico`. D-002 queda sustituida en lo referente al número de módulos; se mantiene el `pom` padre y el `mvn verify` único.

**Alternativas:** Mantener solo `servidor` y `cliente` y justificarlo ante el profesor.

**Motivo:** Es lo que pide el enunciado, y permite versionar y entregar cada componente de forma independiente con SemVer.

**Consecuencias:** Hay que reestructurar los `pom.xml` y fijar el reparto exacto de módulos y sus versiones en el plan de gestión de configuración (pendiente).

## D-006 · Replanificación de las iteraciones

**Fecha:** 09/11 · It. 0 · Acta: 09/11

**Contexto:** La planificación inicial situaba las iteraciones 1 a 13 entre el 02/11 y el 18/11 y la iteración 14 entre el 19/11 y el 20/11. A fecha 09/11 solo se ha completado la iteración 0 (estructura Maven, plantilla de issues, decisiones y plan de configuración), por lo que esas fechas ya no son alcanzables.

**Decisión:** Se mantiene la agrupación de casos de uso por iteración (D-004) y se desplazan las fechas: iteraciones 1 a 13 entre el 16/11 y el 11/12, e iteración 14 (integración, despliegue y manual) hasta el 14/12. La entrega de la práctica es el 15/12.

**Alternativas:** Mantener las fechas originales y documentar la desviación; reducir el alcance eliminando casos de uso de baja prioridad.

**Motivo:** Las fechas originales exigían terminar una iteración por día con todo el equipo a tiempo completo, algo no realista junto al resto de la carga del cuatrimestre. Replanificar permite un seguimiento coherente con los issues y el tablero.

**Consecuencias:** Se actualizan la página Planificación de la wiki y el calendario de versiones del plan de gestión de configuración. La desviación y sus causas se analizan en el documento de teoría. Las iteraciones 1 a 4 (servidor y administración) pasan a ser las primeras de la nueva agenda.

## D-007 · Características de calidad prioritarias (ISO 25010)

**Fecha:** 09/11 · It. 0 · Acta: 09/11

**Contexto:** El sistema gestiona datos clínicos de pacientes y debe integrarse con SSO, HCE, admisión y RIS/PACS mediante estándares sanitarios (DICOM, HL7, FHIR).

**Decisión:** Se priorizan seis de las ocho características de ISO 25010: seguridad, compatibilidad (interoperabilidad), adecuación funcional, mantenibilidad, usabilidad y fiabilidad. Eficiencia de desempeño y portabilidad se consideran secundarias.

**Alternativas:** Aplicar las ocho características con el mismo peso.

**Motivo:** El riesgo principal es la exposición de datos clínicos y el fallo de las integraciones; la mantenibilidad es clave en un desarrollo iterativo con agentes de IA y la usabilidad condiciona a pacientes y personal no técnico.

**Consecuencias:** El plan de gestión de calidad define métricas y actividades de control para esas seis características. Se derivan requisitos no funcionales adicionales a los R1 a R6 actuales.

## D-008 · Centralizar los informes de pruebas en el POM principal

**Fecha:** 16/11 · It. pendiente · Acta: 30/11

**Contexto:** La práctica S.04.02 requiere informes HTML de pruebas y cobertura para `cliente` y `servidor`, accesibles desde un sitio local.

**Decisión:** Configurar Surefire, JaCoCo y Maven Site en el POM principal. JaCoCo avisará si un módulo queda por debajo del 75 % de cobertura de líneas.

**Alternativas:** Repetir la configuración en los POM de `cliente` y `servidor`.

**Motivo:** Ambos módulos heredan el POM principal, lo que permite compartir las versiones de los plugins y el umbral de cobertura.

**Consecuencias:** `mvn clean install site site:stage` prepara el sitio local en `target/staging` con los informes de cada módulo.


## D-009 · Reparto de los casos de uso

**Fecha:** 12/11 · It. 0 · Acta: 30/11

**Contexto:** Hay 41 casos de uso en 13 iteraciones y hay que asignarlos a las 6 personas del equipo con un issue cada uno (#9).

**Decisión:** Cada persona lleva 7 casos de uso, menos el coordinador, que lleva 6 porque se encarga de las entregas y los merges a `main`. Cada iteración tiene un responsable de módulo; solo las iteraciones 8 y 9 se reparten entre dos personas. El reparto está en `docs/reparto-casos-de-uso.md`.

**Alternativas:** Repartir por rol; dar iteraciones enteras, que deja cargas de 6 a 8 casos de uso.

**Motivo:** Que la carga sea parecida y que todos tengan trabajo al principio y al final.

**Consecuencias:** Un issue por caso de uso, asignado a su responsable. Si el equipo quiere cambiar el reparto, se hace en acta.


## D-010 · CU23 se hace antes que CU11

**Fecha:** 12/11 · It. 5 y 7 · Acta: 30/11

**Contexto:** En la planificación, asignar citas (CU23, iteración 5) va antes que solicitar pruebas (CU11, iteración 7), pero para dar una cita hace falta una solicitud.

**Decisión:** No se cambia el orden. En la iteración 5 las solicitudes se simulan con datos de prueba y en la 7 se sustituyen por las reales.

**Alternativas:** Adelantar la iteración 7.

**Motivo:** Cambiar el orden obligaría a rehacer fechas y costes ya aprobados en D-006.

**Consecuencias:** Al llegar a la iteración 7 hay que revisar las pruebas de la iteración 5.

## D-011 · Interfaz JavaFX para el alta de pacientes

**Fecha:** 23/11 · It. 4 · Acta: 30/11

**Contexto:** El CU20 dispone de un formulario HTML. Los profesores han indicado que las interfaces gráficas del proyecto deben realizarse con JavaFX.

**Decisión:** Sustituir la pantalla HTML de alta de pacientes por una interfaz JavaFX en el módulo `cliente`. Esta decisión sustituye la entrada D-040 titulada «Formulario web para el alta de pacientes» en lo relativo a la interfaz del CU20.

**Alternativas:** Mantener el formulario HTML acordado para el CU20.

**Motivo:** Adaptar la implementación a la indicación docente sobre la tecnología de interfaz gráfica.

**Consecuencias:** Crear la pantalla JavaFX, adaptar su conexión con el servidor y actualizar las pruebas y la documentación del CU20. Queda pendiente aclarar con los profesores cómo se aplica el acceso web mencionado en el enunciado.

## D-012 · Interfaz JavaFX para gestión de roles y permisos (CU34)
**Fecha:** 25/11 · It. 2 · Acta: 30/11
**Contexto:** La issue #70 requiere sustituir el formulario HTML de roles y permisos por una interfaz gráfica JavaFX conectada con el servicio.
**Decisión:** Implementar `ClienteRolesPermisos` y `AplicacionRolesPermisos` en el módulo `cliente` comunicándose por HTTP con `ServidorSeguridad`, eliminar `roles-permisos.html` y verificar la interfaz con JUnit 6 y Monocle.
**Alternativas:** Acoplar directamente el módulo `cliente` a las clases de `servidor`.
**Motivo:** Mantener la separación de procesos y el mismo patrón cliente HTTP + JavaFX utilizado en admisión (`ClienteAltaPacientes` y `AplicacionAdmision`).
**Consecuencias:** Permite gestionar roles y permisos desde JavaFX manteniendo intacta la lógica de negocio y la API HTTP del servidor.

## D-013 · Actualizar la planificación y adelantar la primera release

**Fecha:** 30/11 · It. 4 · Acta: 30/11

**Contexto:** La planificación anterior no reflejaba el trabajo en paralelo. El CU20 ya estaba en marcha antes de que hubiera actividad en la iteración de auditoría, y también se adelantaron casos de uso de solicitudes, agendas e informes. El Trabajo teórico 1 situaba la release 0.1.0 al cierre de Elaboración y todavía no se ha publicado una versión en `main`.

**Decisión:** Adoptamos la planificación revisada del 30/11. Permitimos el solapamiento entre iteraciones cuando sus tareas puedan avanzar de forma independiente o los contratos necesarios estén definidos. Fijamos el cierre previsto de Elaboración para el 04/12, el de Construcción para el 11/12 y el de Transición para el 14/12, con entrega el 15/12. Adelantamos la release 0.1.0 a un hito intermedio de la iteración 4, con fecha objetivo del 30/11 y publicación tras verificar el incremento.

**Alternativas:** Ejecutar todas las iteraciones de forma estrictamente secuencial. Esperar al cierre de Elaboración para publicar la primera release, como se había previsto en el Trabajo teórico 1.

**Motivo:** La nueva planificación refleja el avance real y permite que el trabajo de pacientes y el de auditoría progresen en paralelo donde sus dependencias lo permitan. Adelantar la primera release permite fijar en `main` una versión reproducible y empezar a registrar qué casos de uso y versiones de los módulos contiene cada entrega.

**Consecuencias:** Se actualiza la planificación de la wiki y se enlaza esta decisión en las iteraciones afectadas. La 0.1.0 se prepara en `release/0.1.0` desde un commit verificado de `develop`. Tras integrar el PR en `main`, se etiqueta el commit con `v0.1.0` y se publica la Release con los casos de uso y las versiones de los módulos incluidos. El POM padre identifica el producto como `0.1.0`. Según D-005, los módulos conservan su numeración propia. `cliente` y `servidor` se cierran en `1.1.0` porque incorporan CU34 además de CU20. `integracion`, `it07` e `it12` se cierran en `0.1.0` como primera versión de esos módulos. Las fechas reales de cierre se registran por iteración cuando se completa y verifica su alcance.

## D-014 · Mantener la agrupación de los casos de uso adelantados

**Fecha:** 30/11 · It. 4 · Acta: 30/11

**Contexto:** Parte del trabajo avanzó antes de las fechas de inicio que fija la planificación revisada. CU20, CU11 y CU30 ya se incluyeron en `v0.1.0`. CU14, CU26 y CU27 tenían avances en la rama de agendas, y CU10 en su rama de seguimiento.

**Decisión:** Mantener cada caso de uso en la iteración funcional a la que está asignado, conforme a D-004. La tabla de planificación recoge las fechas previstas del calendario revisado en la columna «Inicio», con una referencia a esta decisión para el trabajo adelantado.

**Alternativas:** Crear una iteración anterior que agrupe los casos de uso adelantados y dejar sus iteraciones actuales con el trabajo restante.

**Motivo:** La agrupación funcional mantiene juntos los casos de uso relacionados y facilita seguir la evolución del módulo. Agrupar por fecha mezclaría solicitudes, agendas, seguimiento e informes.

**Consecuencias:** Los adelantos quedan documentados en los issues, PR y commits correspondientes. La versión `v0.1.0` sigue vinculada a los casos de uso que incluye. El fin real de una iteración se anota al completar y verificar todo su alcance.

## D-015 · Modificar todos los datos del paciente, incluido el DNI

**Fecha:** 23/11 · It. 4 · Acta: 07/12

**Contexto:** CU21 permite corregir y actualizar una ficha. Los pacientes se localizan mediante su DNI, que debe ser único.

**Decisión:** Permitir modificar DNI, nombre, apellido, edad y teléfono. La operación identifica la ficha por su DNI actual. Un cambio de DNI actualiza también la clave con la que se recupera el paciente.

**Alternativas:** Pendientes de documentar.

**Motivo:** Permitir corregir cualquiera de los datos registrados, incluidos errores en el documento de identidad.

**Consecuencias:** Comprobar que el paciente existe, reutilizar las validaciones del alta e impedir un DNI perteneciente a otro paciente. Ante un rechazo se conserva la ficha original. Añadir pruebas de búsqueda por el nuevo DNI y de ausencia por el anterior.

## D-016 · Mantener la estructura Maven de admisión para CU22

**Fecha:** 03/12 · It. 4 · Acta: 07/12

**Contexto:** El issue #26 sitúa CU22 en la iteración 4 e indica el módulo `it04`. En el repositorio, CU20 y CU21 ya se reparten entre `servidor` y `cliente`, y ambos usan el mismo flujo de admisión.

**Decisión:** Implementar CU22 en los módulos existentes. Las reglas de baja y la operación HTTP irán en `servidor`. La pantalla JavaFX y el cliente HTTP irán en `cliente`. CU22 conserva su asignación a la iteración 4 en la planificación.

**Alternativas:** Crear un módulo Maven `it04` y trasladar allí el conjunto de funcionalidades de admisión para aplicar D-005 a esta iteración.

**Motivo:** La baja actúa sobre el mismo registro de pacientes que el alta y la modificación. Mantener el reparto actual permite reutilizar ese registro, la búsqueda por DNI y la aplicación JavaFX sin reorganizar los casos de uso ya integrados.

**Consecuencias:** El código y las pruebas de CU22 se incorporarán a `servidor` y `cliente` según su responsabilidad. El incremento de versión de ambos módulos se acordará al preparar el PR de CU22.

## D-017 · Publicar la v0.2.0 al cerrar la iteración 4

**Fecha:** 04/12 · It. 4 · Acta: 07/12

**Contexto:** La `v0.1.0` se publicó el 30/11 como hito intermedio de la iteración 4 e incluyó CU20. Con CU21 y CU22 integrados en `develop`, se completa el alcance previsto de Pacientes. `develop` también incorpora CU35 de Auditoría. Las iteraciones 2 y 3 tienen casos de uso pendientes.

**Decisión:** Publicar la `v0.2.0` como release de cierre de la iteración 4 desde un incremento verificado de `develop`. La release incorpora CU21 y CU22 de la iteración 4 y CU35 de la iteración 3.

**Alternativas:** Pendientes de documentar en el acta.

**Motivo:** La release identifica la primera versión del producto que reúne todo el alcance de Pacientes y permite publicar el avance de Auditoría ya integrado.

**Consecuencias:** El producto pasa a `0.2.0`. Los módulos `cliente` y `servidor` pasan a `1.2.0` con CU21 y CU22. El módulo `it03` publica su primera versión, `0.1.0`, con CU35. Se prepara `release/0.2.0`, se integra mediante PR en `main` y se publica la Release de GitHub con la etiqueta `v0.2.0`. La planificación registra el cierre de la iteración 4 y la publicación de CU35. Las iteraciones 2 y 3 siguen abiertas hasta completar y verificar su alcance.

## D-018 · Ubicación de CU33 en servidor y cliente (Iteración 2)

**Fecha:** 04/12 · It. 2 · Acta: 07/12

**Contexto:** El issue de CU33 sitúa el caso de uso en la iteración 2 e indica el módulo `it02` conforme a D-005. Sin embargo, CU34 (el otro caso de uso de la iteración 2, según D-004 y D-009) ya se encuentra implementado en `servidor` y `cliente` con interfaz gráfica JavaFX (D-012) y comunicación HTTP autenticada.

**Decisión:** Implementar CU33 en los módulos existentes `servidor` (paquetes `configuracion` y `configuracion.web`) y `cliente` (paquete `configuracion`), manteniendo el patrón cliente HTTP + JavaFX y reutilizando `ServicioSso` del módulo `integracion`.

**Alternativas:** Crear un módulo Maven `it02` independiente para CU33 y trasladar o dejar separado CU34.

**Motivo:** Mantener la coherencia estructural dentro de la Iteración 2 junto a CU34 y seguir el mismo criterio adoptado en D-016 para evitar fragmentación innecesaria entre el backend HTTP y la aplicación JavaFX.

**Consecuencias:** El dominio, las validaciones previas, la instantánea inmutable de parámetros, el historial de cambios y el servidor HTTP `/parametros` residen en `servidor`; el cliente HTTP y la pantalla JavaFX residen en `cliente`. El incremento de versión de ambos módulos se acordará al preparar la siguiente release.


## D-019 · Reparto de CU12 entre it07 y cliente

**Fecha:** 04/12 · It. 7 · Acta: 07/12

**Contexto:** CU12 pertenece a la iteración 7 (`it07`). Las interfaces gráficas del proyecto son JavaFX y el equipo las reúne en el módulo `cliente`, que habla con el servidor por HTTP.

**Decisión:** Las reglas de seguimiento y el servidor HTTP van en `it07`, con la autenticación SSO simulada de `integracion`. La pantalla JavaFX va en `cliente`. `it07` pasa a `0.2.0-SNAPSHOT` y `cliente` a `1.3.0-SNAPSHOT`.

**Alternativas:** Poner la pantalla en `it07` y añadirle las dependencias de JavaFX.

**Motivo:** Se mantiene el patrón ya usado en admisión y en roles y permisos.

**Consecuencias:** El alta de pacientes se simula en `it07` hasta integrar el registro de Admisión. Los datos de los seguimientos se guardan en memoria. La planificación prevé la iteración 7 del 05/12 al 07/12 y CU12 se empieza el 04/12, dentro del solapamiento que permite D-013.


## D-020 · Repartir las validaciones de jornadas y citas entre CU26, CU23 y CU24

**Fecha:** 17/11 · It. 8 · Acta: 07/12

**Contexto:** El issue CU26 incluye impedir solapamientos entre citas, mientras que CU23 y CU24 realizan la asignación y reprogramación.

**Decisión:** CU23 y CU24 comprobarán los solapamientos mediante una regla compartida y respetarán la jornada del médico. CU26 gestionará las jornadas y rechazará cambios que dejen citas activas fuera del horario o eliminen una jornada con citas activas. Las operaciones rechazadas conservarán el estado anterior.

**Alternativas:** Concentrar la comprobación de solapamientos en CU26.

**Motivo:** La asignación y reprogramación modifican los intervalos ocupados por las citas. La edición de jornadas modifica el horario que las contiene. Cada operación debe comprobar las restricciones sobre los datos que modifica.

**Consecuencias:** Actualizar los issues CU26, CU23 y CU24, definir el contrato para consultar las citas existentes y añadir pruebas de conflictos, límites y conservación del estado tras un rechazo.

## D-021 · Registro inmutable, decorador HCE y visor JavaFX de accesos clínicos (CU36)

**Fecha:** 07/12 · It. 3 · Acta: 07/12

**Contexto:** El RF36 exige registrar cada acceso a datos clínicos, permitir consultarlo por paciente y usuario sin posibilidad de borrar registros, y facilitar su revisión al administrador. El módulo `it03` ya contiene CU35 (`auditoria`).

**Decisión:** Ampliar `it03` (`0.2.0-SNAPSHOT`, con dependencia de `integracion:0.1.0`) con el contrato `AuditoriaAccesosClinicos`, el registro inmutable `RegistroAccesoClinico`, el servicio *append-only* `ServicioAuditoriaAccesos`, el decorador `HceAuditada` sobre `ServicioHce` y el servidor HTTP `ServidorAccesosClinicos` en `/accesos-clinicos` (solo `Rol.ADMINISTRADOR` en `GET`, rechazo `405` a `DELETE`/`PUT`). Añadir en `cliente` el cliente HTTP `ClienteAccesosClinicos` y la pantalla JavaFX de solo lectura `AplicacionAccesosClinicos`.

**Alternativas:** Integrar el registro de accesos directamente dentro de `HceSimulada` en `integracion` o implementar la interfaz de revisión en HTML dentro de `it03`.

**Motivo:** El patrón decorador (`HceAuditada`) respeta el principio abierto/cerrado sin modificar `integracion:0.1.0`, garantiza que todo acceso autorizado o denegado a la HCE quede registrado, y situar la vista de revisión en `cliente` mantiene la coherencia con D-011 y D-019.

**Consecuencias:** `it03` pasa a `0.2.0-SNAPSHOT` incorporando la dependencia de `integracion`. El cliente HTTP y la pantalla JavaFX de auditoría quedan en `cliente` (`1.3.0-SNAPSHOT`) desacoplados por HTTP.
## D-022 · Aplicar el procedimiento docente de cierre de releases

**Fecha:** 07/12 · It. pendiente · Acta: 07/12

**Contexto:** La v0.2.0 ya está publicada y el POM padre de `develop` conserva la misma versión que `main`.

**Decisión:** Aplicar el procedimiento de la diapositiva «Cómo cerrar una release» a cada cierre. Tras publicar una release desde `main`, integrar su rama en `develop` y abrir un segundo PR desde una rama `chore/` para avanzar el POM padre y las referencias al padre a la siguiente versión `-SNAPSHOT`.

**Alternativas:** Pendientes de documentar.

**Motivo:** La convención docente permite identificar en Maven la versión publicada y la que se está desarrollando.

**Consecuencias:** Para el cierre de la v0.2.0, ya incorporada a `develop` mediante el PR #84, el cambio de mantenimiento propone `0.3.0-SNAPSHOT` como versión de desarrollo. En cada cierre se conserva la rama de release y se registran en la tabla de iteraciones la fecha real de fin, las versiones y el enlace a la Release, además de registrar el cierre en el acta.
## D-023 · Replanificación por retraso de 3 días en CU23
**Fecha:** 07/12 · It. 5 · Acta: 07/12

**Contexto:** El desarrollo, integración y verificación completa de CU23 ha requerido 3 días adicionales respecto a la fecha de fin prevista en la planificación de la iteración 5.

**Decisión:** Ampliar en 3 días el plazo de cierre de CU23 en la planificación de la iteración 5, manteniendo íntegros tanto el alcance funcional como los criterios de aceptación y cobertura de pruebas exigidos.

**Alternativas:** Cerrar el caso de uso en la fecha prevista recortando casos de prueba o dejando pendiente la integración completa para una iteración posterior.

**Motivo:** Priorizar la calidad del producto y el cumplimiento de la definición de terminado (implementación completa, pruebas unitarias y de interfaz con cobertura superior al 75 % y documentación actualizada) frente a un cierre parcial que introduciría deuda técnica.

**Consecuencias:** Se actualiza la fecha de fin real en la tabla de planificación de la Wiki dejando constancia de esta desviación (`D-023`). El resto de casos de uso dependientes mantienen su planificación sin comprometer la estabilidad de `develop`.
## D-024 · Registrar el médico solicitante y los estados de la solicitud (CU13)
**Fecha:** 07/12 · It. 7 · Acta: 07/12

**Contexto:** CU13 exige que cada médico consulte solo sus propias solicitudes y vea su estado (pendiente, citada, realizada, con informe), con filtro por estado. `SolicitudPrueba` no guardaba quién la había solicitado y su estado no podía cambiar.

**Decisión:** Añadir a `SolicitudPrueba` el identificador del médico solicitante, tomado del usuario autenticado por el SSO simulado de `integracion`. El estado avanza solo en el orden PENDIENTE → CITADA → REALIZADA → CON_INFORME mediante `marcarCitada`, `marcarRealizada` y `marcarConInforme` de `SolicitudPruebas`, que invocarán los casos de uso de citas, realización e informes. La consulta y el servidor HTTP `/solicitudes` (solo `Rol.MEDICO`) van en `it07` y la pantalla JavaFX con filtro, en `cliente`, igual que en D-019 para CU12.

**Alternativas:** Filtrar las solicitudes por paciente en lugar de por médico, o dejar los estados fijos hasta que existan los casos de uso que los cambian.

**Motivo:** Sin el médico solicitante no se puede cumplir el criterio «solo ve sus propias solicitudes», y fijar ya las transiciones evita que los demás casos de uso cambien el estado de forma incoherente.

**Consecuencias:** Las solicitudes que genera automáticamente CU12 no tienen médico asignado y no aparecen en CU13 hasta que el seguimiento registre quién lo prescribió. `it07` y `cliente` mantienen las versiones `0.2.0-SNAPSHOT` y `1.3.0-SNAPSHOT` de D-019.

## D-025 · Servidor HTTP y pantalla JavaFX del informe de ocupación (CU30)

**Fecha:** 08/12 · It. 12 · Acta: pendiente

**Contexto:** CU30 se adelantó a la v0.1.0 solo con el cálculo del informe (`InformeOcupacion` en `it12`), sin interfaz. La profesora pidió las interfaces en JavaFX.

**Decisión:** Añadir a `it12` el servidor HTTP `ServidorInformes` en `/informes/ocupacion` (puerto 8085, solo `Rol.ADMINISTRATIVO`, con `formato=csv` para la exportación), autenticado con el SSO simulado de `integracion:0.1.0`. El cliente HTTP y la pantalla JavaFX van en `cliente`, en el paquete `informes`, igual que en D-019 y D-024.

**Alternativas:** Que la pantalla calcule el informe llamando directamente a `it12`, sin servidor.

**Motivo:** Se mantiene el patrón cliente-servidor del resto de pantallas y el control de acceso por rol queda en el servidor.

**Consecuencias:** `it12` pasa a `0.2.0-SNAPSHOT`, porque la `0.1.0` ya está publicada. Las agendas se simulan en el servidor hasta integrar las de la iteración 8.

## D-026 · Integrar la realización de pruebas con solicitudes y citas

**Fecha:** 07/12 · It. 10 · Acta: pendiente

**Contexto:** El CU17 exige una cita previa y que el estado y la fecha y hora de realización sigan disponibles al volver a consultar la prueba. CU23 ya actualiza la solicitud a `CITADA` en `it07` al asignar la cita en su rama de desarrollo.

**Decisión:** Crear `it10` con el nombre Maven «Realización e informes clínicos». El servicio del CU17 usará el registro compartido de solicitudes de `it07`. Ese registro aplicará como una sola operación la transición de `CITADA` a `REALIZADA` y guardará la fecha y hora de realización junto a la solicitud.

**Alternativas:** Guardar el estado de realización en un registro independiente de `it10` y combinar ambos registros en cada consulta.

**Motivo:** La asignación, la realización y la consulta usan el mismo identificador y comparten el estado de la solicitud. Una única actualización conserva juntos el estado y su fecha y protege el registro frente a intentos simultáneos.

**Consecuencias:** `it10` empieza en `0.1.0-SNAPSHOT` y depende de `it07`. CU23 debe marcar `CITADA` al guardar la cita y CU25 debe retirar ese estado al cancelar la cita vigente. Citas y realización compartirán la instancia del registro y la sincronización de sus transiciones. La prueba integrada de asignar y realizar se ejecutará al reunir ambas implementaciones. El contrato se documenta en el apartado «Contratos e interfaces» de la [issue #47](https://github.com/ivanmc28/ISO26-ISO2-3C1.01/issues/47).

## D-027 · Consulta de informes e imágenes con auditoría de accesos (CU16)

**Fecha:** 08/12 · It. 10 · Acta: pendiente

**Contexto:** El RF16 exige que el médico consulte los informes y las imágenes de las pruebas de sus pacientes, solo cuando tenga relación asistencial con ellos, y que cada acceso quede registrado para la auditoría. CU15 ya define en `it10` el informe (`InformePrueba`), su ciclo de vida y el puerto `AccesoAsistencial`. `integracion` ofrece las imágenes simuladas mediante `ServicioRisPacs`, y `it03` el registro de accesos clínicos de D-021.

**Decisión:** Implementar en `it10`, en el paquete `es.uclm.esi.iso2.informes.consulta`, el servicio `ConsultaInformes`, que devuelve un `InformeConImagenes` (informe e imágenes asociadas). Su alcance es el siguiente:
- Solo se muestran informes en estado `FINALIZADO`. Los borradores quedan en el ámbito de CU15.
- La relación asistencial se comprueba con `AccesoAsistencial`, igual que en CU15.
- Cada acceso, autorizado o denegado, se registra en `AuditoriaAccesosClinicos` de `it03` con el tipo de dato `INFORME_PRUEBA`. Por eso `it10` pasa a depender de `it03:0.2.0`.
- Las imágenes se relacionan con la prueba mediante `ImagenEstudio.idPrueba = String.valueOf(idSolicitud)`, sin modificar `integracion:0.1.0`.

**Alternativas:** Mostrar también los borradores marcados como tales. Definir en `it10` un puerto de auditoría propio en lugar de reutilizar el de `it03`. Añadir a `ImagenEstudio` un identificador numérico de solicitud. Ubicar las clases nuevas en el paquete `es.uclm.esi.iso2.informes`.

**Motivo:** Un borrador puede cambiar y no constituye un resultado clínico consultable. Reutilizar la auditoría de `it03` mantiene en un solo registro todos los accesos a datos clínicos, que es lo que revisa el administrador en CU36. Usar el identificador de la solicitud como texto evita publicar una nueva versión de `integracion`. El subpaquete `consulta` evita añadir más clases al paquete `es.uclm.esi.iso2.informes`, que ya usa también `it12`.

**Consecuencias:** `it10` depende de `it03`, `it07` e `integracion`. El paquete `es.uclm.esi.iso2.informes`, compartido entre `it10` (CU15) y `it12`, queda como deuda técnica pendiente de resolver por el equipo. El contrato se documenta en el apartado «Contratos e interfaces» de la [issue #46](https://github.com/ivanmc28/ISO26-ISO2-3C1.01/issues/46).

## D-028 · Desarrollar CU16 desde `develop` mientras CU15 y CU17 siguen en revisión

**Fecha:** 08/12 · It. 10 · Acta: pendiente

**Contexto:** CU16 necesita las clases de informes de CU15, pero los PR de CU15 y CU17 siguen abiertos y `develop` todavía no contiene el módulo `it10`. Según Git Flow, las ramas `feature/` deben salir de `develop`.

**Decisión:** Crear `feature/CU16` desde `develop`. Incorporar el módulo `it10` y copiar literalmente, sin modificarlas, las clases de producción de CU15 que necesita CU16 (`InformePrueba`, `CorreccionInforme`, `AccesoAsistencial` y `ServicioInformes`). Cuando se integren CU15 y CU17, integrar `develop` en `feature/CU16` y resolver los conflictos antes de revisar su PR.

**Alternativas:** Crear `feature/CU16` desde `feature/CU15`, o esperar a que se integre CU15 para empezar CU16.

**Motivo:** Partir de `develop` respeta Git Flow y no bloquea CU16 a la espera de la revisión de CU15. Copiar las clases sin cambios hace que Git las integre sin conflicto cuando llegue CU15.

**Consecuencias:** Ninguna clase copiada de CU15 se modifica en `feature/CU16`. Si CU15 cambia durante su revisión, hay que volver a copiarlas. Se espera un conflicto en `it10/pom.xml`, porque CU15 y CU17 lo crean con versiones distintas (`0.2.0` y `0.1.0`) y CU16 añade la dependencia de `it03`. La versión de `it10` que fije CU16 queda pendiente del criterio de incremento del equipo. Los identificadores D-025 y D-026 están reservados por las ramas de CU15 y CU17.

## D-029 · Servidor HTTP en `it10` y pantalla JavaFX en `cliente` para CU16

**Fecha:** 08/12 · It. 10 · Acta: pendiente

**Contexto:** El médico necesita una interfaz para consultar los informes e imágenes de sus pacientes. Las interfaces gráficas del proyecto se hacen con JavaFX, y CU12, CU13 y CU36 separan el servicio, expuesto por HTTP, de la pantalla, situada en `cliente` (D-019, D-021 y D-024).

**Decisión:** Añadir a `it10` el servidor HTTP `ServidorInformes`, que expone `GET /informes` en el puerto de demostración `8086`. La operación recibe exactamente uno de estos parámetros: `paciente=DNI` o `solicitud=N`. Requiere sesión Bearer y responde con un informe por línea, con los campos codificados como formulario y un campo `imagen` por cada imagen. Los errores se traducen así:
- `401`: sesión ausente o no válida.
- `403`: el usuario no es médico o no tiene relación asistencial con el paciente.
- `404`: la solicitud no existe o no tiene informe finalizado.
- `400`: los parámetros no son válidos.
- `405`: el método no es `GET`.

Añadir a `cliente` el cliente HTTP `informes.ClienteInformes` y la pantalla `informes.AplicacionInformes`. La pantalla consulta por DNI, lista los informes finalizados y muestra el texto y las imágenes del informe seleccionado.

**Alternativas:** Hacer la pantalla en `it10` llamando directamente a `ConsultaInformes`, o mostrar los informes en una página HTML servida por `it10`.

**Motivo:** Mantener el mismo reparto entre servicio y pantalla que en CU12, CU13 y CU36 deja la interfaz desacoplada por HTTP y evita que `cliente` dependa de los módulos de iteración. Codificar el texto del informe como formulario permite transmitir saltos de línea y separadores sin romper el formato de una línea por informe.

**Consecuencias:** La auditoría y el control de acceso siguen en `ConsultaInformes`, así que el servidor no añade reglas propias. `cliente` incorpora el paquete `informes`. Su incremento de versión, igual que el de `it10`, queda pendiente del criterio del equipo (D-028).

## D-030 · Desarrollar CU18 desde `develop` reutilizando el módulo `it10` de CU16

**Fecha:** 09/12 · It. 10 · Acta: pendiente

**Contexto:** CU18 se implementa en el módulo `it10`, que solo existe en `feature/CU16`. El PR de CU16 sigue abierto y no hay fecha prevista para integrarlo en `develop`. Según Git Flow, las ramas `feature/` deben salir de `develop`.

**Decisión:** Crear `feature/CU18` desde `develop` y copiar literalmente de `feature/CU16`, sin modificarlos, el `pom.xml` raíz (la línea `<module>it10</module>`), `it10/pom.xml` y el contrato `AccesoAsistencial`, como se hizo en D-028. El código de CU18 va en el paquete `es.uclm.esi.iso2.informes.incidencias` y no modifica ninguna clase de CU15 ni de CU16.

**Alternativas:** Esperar a que se integre CU16 para crear la rama desde `develop`, o crear `feature/CU18` desde `feature/CU16`.

**Motivo:** No se sabe cuándo se integrará CU16 y CU18 no puede quedar bloqueado. Partir de `develop` respeta Git Flow. Como los ficheros copiados son idénticos a los de `feature/CU16`, Git los integra sin conflicto, y CU18 solo necesita de CU16 el contrato `AccesoAsistencial`.

**Consecuencias:** Los ficheros copiados no se modifican en `feature/CU18`. Si cambian en `feature/CU16` durante su revisión, hay que volver a copiarlos. Cuando se integre CU16, hay que integrar `develop` en `feature/CU18` antes de revisar su PR. `it10/pom.xml` incluye la dependencia de `it03`, que CU18 no usa. La versión de `it10` sigue siendo la de CU16 (`0.2.0`), y su incremento queda pendiente del criterio del equipo (D-028).

## D-031 · Ciclo de vida y trazabilidad de los informes de pruebas

**Fecha:** 07/12 · It. 10 · Acta: pendiente

**Contexto:** El CU15 exige que los informes se creen sobre pruebas realizadas, se guarden como borrador hasta su finalización y conserven el rastro de cualquier modificación posterior. El CU16 necesita recuperar el informe correspondiente a la misma prueba y al mismo paciente.

**Decisión:** Mantener un informe por solicitud, identificado mediante `idSolicitud`. Un médico con acceso asistencial puede guardar y retomar el borrador mientras la solicitud está en `REALIZADA`. El borrador admite guardados vacíos o parciales y el informe usa un único campo de texto clínico. Al finalizar, el texto debe contener algún carácter distinto de espacio en blanco y la solicitud pasa a `CON_INFORME` en la misma operación. El CU16 consulta la versión finalizada vigente. Un médico con acceso asistencial puede corregirla mediante una operación que conserva la versión anterior completa y registra su identidad, la fecha y hora y el motivo de la corrección.

**Alternativas:** Dividir el contenido en campos clínicos obligatorios o reservar las correcciones al autor del informe.

**Motivo:** El identificador compartido permite recuperar el informe desde la prueba registrada por el CU17. Un único campo cubre la redacción que describe la ficha. Las correcciones por médicos con acceso asistencial permiten mantener el informe actualizado y conservar quién cambió qué, cuándo y por qué.

**Consecuencias:** El CU15 reutiliza el registro de solicitudes de `it07` y debe guardar la finalización y el cambio de estado como una sola operación. Las correcciones mantienen el estado `CON_INFORME`. El CU16 recupera la versión finalizada vigente mediante el mismo `idSolicitud`. El contrato se documenta en la [issue #45](https://github.com/ivanmc28/ISO26-ISO2-3C1.01/issues/45).

## D-032 · Servidor HTTP y pantalla JavaFX del informe de tiempos de espera (CU31)

**Fecha:** 11/12 · It. 12 · Acta: pendiente

**Contexto:** CU31 entró en la `v0.3.0` solo con el cálculo del informe (`InformeTiemposEspera` en `it12`), sin interfaz. La profesora pidió las interfaces en JavaFX, y CU30 ya tiene su pantalla (D-025).

**Decisión:** Añadir a `ServidorInformes` la ruta `/informes/esperas` en el mismo puerto 8085, con los parámetros `desde`, `hasta`, `tipo` (opcional) y `formato=csv`, y el mismo control de acceso que CU30 (solo `Rol.ADMINISTRATIVO`). El cliente HTTP y la pantalla van en el paquete `informes` de `cliente`, como los de CU30.

**Alternativas:** Un servidor propio para CU31 en otro puerto.

**Motivo:** Los informes de gestión son del mismo actor y del mismo módulo. Un solo servidor evita repetir la autenticación y el arranque, y las rutas de CU30 no cambian.

**Consecuencias:** Las solicitudes se simulan en el servidor hasta integrar las de las iteraciones 5 y 7. El método `iniciar` anterior se conserva para que las pruebas de CU30 no cambien.

## D-033 · Ruta y pantalla JavaFX del informe de cancelaciones (CU32)

**Fecha:** 11/12 · It. 12 · Acta: pendiente

**Contexto:** CU32 está en `develop` solo con el cálculo del informe (`InformeCancelaciones` en `it12`), sin interfaz.

**Decisión:** Seguir D-032: añadir a `ServidorInformes` la ruta `/informes/cancelaciones` (parámetros `desde`, `hasta` y `formato=csv`, solo `Rol.ADMINISTRATIVO`) y su cliente y pantalla en el paquete `informes` de `cliente`. El texto devuelve una línea por motivo, ordenada alfabéticamente; el total lo calcula la pantalla.

**Alternativas:** Incluir una línea de total en la respuesta, como en el CSV.

**Motivo:** Cada línea tiene el mismo formato y el total se deduce de ellas sin ambigüedad.

**Consecuencias:** Las cancelaciones se simulan en el servidor hasta integrar las de CU25.

## D-034 · Correspondencia entre la solicitud y su entrada de lista de espera (CU23–CU27)

**Fecha:** 12/12 · It. pendiente · Acta: pendiente

**Contexto:** `VinculosEspera.vincular` (CU23, PR #97) comprobaba que la entrada de espera de CU27 existiera y que fuera del mismo paciente, pero no que correspondiera a la solicitud. Una solicitud podía vincularse a la entrada de otra solicitud del mismo paciente. Al confirmar la cita se retiraba la entrada equivocada: la otra solicitud seguía pendiente y se quedaba sin su entrada ([issue #99](https://github.com/ivanmc28/ISO26-ISO2-3C1.01/issues/99)). `EntradaEspera` identifica la prueba con un `idPrueba` de texto, y la solicitud tiene un `tipoPrueba`. Faltaba fijar cómo se relacionan.

**Decisión:** El `idPrueba` de una entrada de lista de espera es el tipo de prueba, como describe el plan de pruebas de CU27. Una entrada solo puede vincularse a una solicitud si su `idPrueba` coincide con el `tipoPrueba` de la solicitud. No se distinguen mayúsculas ni espacios en los extremos, igual que con el DNI. Si no coinciden, `vincular` lanza `IllegalArgumentException` y no crea el vínculo. Las solicitudes, la lista de espera y los huecos quedan sin cambios. La corrección se hace en la rama `bugfix/99-vinculo-espera-cruzado`.

**Alternativas:** Usar como `idPrueba` el identificador de la solicitud (`String.valueOf(idSolicitud)`), como en D-027 para las imágenes. Pendiente de registrar si el equipo valoró otras.

**Motivo:** CU27 ya trata `idPrueba` como tipo de prueba: sus pruebas y su lista usan el par paciente–prueba e impiden dos entradas del mismo paciente para la misma prueba. Además, las entradas pueden existir antes de que haya una solicitud concreta. Usar el identificador de la solicitud obligaría a cambiar CU27 y no permitiría registrar entradas sin solicitud. Comparar sin distinguir mayúsculas ni espacios sigue el criterio que ya se aplica al DNI en el mismo vínculo.

**Consecuencias:**
- Las pruebas de `it05` usan entradas cuyo `idPrueba` es el tipo de la solicitud (`Resonancia`, `TAC`).
- Se añaden las pruebas CP99-01 a CP99-04 en `VinculosEsperaTest` y `ServiciosCitasListaEsperaTest`, incluida la regresión con la misma instancia de lista que usa CU27.
- Si un paciente tiene dos solicitudes del mismo tipo, solo una puede vincularse, porque CU27 admite una única entrada por paciente y prueba.
- Las pantallas o adaptadores de CU27 deben registrar como `idPrueba` el mismo texto de tipo de prueba que usan las solicitudes.
- Hay que añadir la trazabilidad a `docs/pruebas/CU23.md`.

## D-035 · Conectar el informe de tiempos de espera a los registros de solicitudes y citas (CU31)

**Fecha:** 12/12 · It. 12 · Acta: pendiente

**Contexto:** CU31 se integró en `develop` con su ruta `/informes/esperas` y su pantalla JavaFX (D-032), pero `FuenteEsperas` solo tenía implementaciones de demostración y de prueba: el informe no leía las solicitudes de `it07` ni las citas de `it05` (issue #91, seguimiento de #52 y #68). `SolicitudPruebas` no permitía listar todas las solicitudes y fechaba cada alta con `LocalDateTime.now()`, por lo que no se podían preparar registros con fechas conocidas.

**Decisión:** Tratar la falta de conexión como un defecto de CU31 y corregirla en la rama `bugfix/91-informe-esperas-registros`, que sale de `develop`. Añadir a `SolicitudPruebas` (`it07`) el método `listar()` y un constructor con `Clock`; el constructor anterior se conserva y usa el reloj del sistema. Crear en `it12` el adaptador `FuenteEsperasRegistros`, que combina `SolicitudPruebas` con `RegistroCitasEnMemoria`: toma como fecha de solicitud `SolicitudPrueba.getFecha()` sin la hora y como fecha de cita `Hueco.fecha()`. Una solicitud sin cita lleva la fecha de cita nula, se cuenta en `solicitudes` y queda fuera de la media y del máximo. El adaptador lee los registros en cada consulta. `it12` pasa a depender de `it05`. Los datos de demostración de `ServidorInformes` se crean en los registros reales.

**Alternativas:** Usar una rama `feature/CU31-...`, porque el issue completa el caso de uso. Recorrer `buscarPorId` desde 1 hasta encontrar un hueco, en lugar de añadir `listar()`. Definir en `it07` una interfaz propia de consulta. Compartir los datos entre servidores mediante una base de datos MySQL.

**Motivo:** El equipo considera que CU31 se dio por integrado sin cumplir un criterio que ya se esperaba: leer los registros de la aplicación. `listar()` no depende de que los identificadores sean consecutivos. El `Clock` sigue el patrón de `ServidorSeguimientos` y permite pruebas de integración con fechas fijas. Un adaptador en `it12` evita que `it07` e `it05` dependan del módulo de informes, y `InformeTiemposEspera` no cambia. La base de datos compartida queda fuera del alcance del issue.

**Consecuencias:** `it07` cambia de código sin cambiar de versión: su versión (`0.2.0`, de la que dependen `it05` e `it10`) está pendiente de acordar con el criterio del equipo. `it12` incorpora de forma transitiva `it07`, `agendas` y `servidor`. Cada servidor mantiene sus registros en memoria: la ruta del puerto 8085 no ve las solicitudes creadas en el servidor de solicitudes (8087) mientras no exista persistencia compartida. Queda resuelta la consecuencia de D-032 sobre las solicitudes simuladas. Las pruebas CP31-36 a CP31-47 se documentan en `docs/pruebas/CU31.md`.

## D-036 · Citas del paciente (CU01–CU04)

**Contexto.** `it05` gestiona las citas, pero `Cita` no guarda la confirmación y solo un administrativo puede reprogramar o cancelar.

**Decisión.** El módulo `it06` lee las citas mediante la interfaz `CitasProgramadas` y guarda aparte confirmaciones y peticiones, ligadas al hueco. El paciente solicita cambio o cancelación y Admisión la tramita. El identificador del usuario paciente es su DNI. La API usa el puerto 8089 y la pantalla JavaFX va en `cliente/miscitas`.

**Alternativas.** Añadir el estado a `Cita` en `it05` (obliga a modificar un módulo de otra iteración); permitir al paciente cancelar directamente (contradice el enunciado sobre quién gestiona las citas).

**Consecuencias.** Datos en memoria. El servidor de demostración usa citas propias: queda pendiente conectarlo con el registro de `it05` y dar a Admisión una pantalla para las peticiones.

## D-037 · Estadísticas del médico y globales (CU19, CU41)

**Contexto.** Las solicitudes están en `it07` y las citas en `it05`. No existe un registro específico de uso de la aplicación.

**Decisión.** El módulo `it13` calcula las métricas a partir de `SolicitudPruebas::listar` y `RegistroCitasEnMemoria::listar`, inyectados como `Supplier`. El periodo filtra por fecha de solicitud. Por «datos de uso» se entienden solicitudes, citas, médicos solicitantes y pacientes. La espera se mide en días desde la solicitud hasta la cita. Puerto 8090.

**Alternativas.** Reutilizar los informes de `it12` (son de Admisión y no filtran por médico); añadir un registro de accesos (requiere cambiar todos los servidores).

**Consecuencias.** El servidor de demostración tiene sus propios datos en memoria: no ve las solicitudes ni las citas creadas en otros servidores.

## D-038 · Incidencias y encuestas de satisfacción (CU09)

**Contexto.** La ficha pide registrar el envío y no fija el formato de la encuesta ni el tamaño de los textos.

**Decisión.** Paquete `opiniones` en `it09`. La encuesta es una puntuación de 1 a 5 con comentario opcional; la incidencia exige descripción. Máximo 500 caracteres. Puerto 8091.

**Alternativas.** Varias preguntas configurables (no lo pide el requisito); un módulo nuevo (la ficha asigna CU09 a `it09`).

**Consecuencias.** Los envíos se guardan en memoria y todavía no hay pantalla para que el personal los consulte.

## D-039 · Publicar la versión 1.0.0 del producto

**Fecha:** 14/12 · It. 14 · Acta: pendiente

**Contexto:** Todos los casos de uso están integrados en `develop`, cuyo POM padre está en `0.4.0-SNAPSHOT`. La v0.3.0 es la última versión publicada. `agendas`, `cliente` e `it07` cambiaron de código desde la v0.3.0 sin cambiar de versión.

**Decisión:** Publicar el producto como `1.0.0` en lugar de `0.4.0`, desde `release/1.0.0`. Los módulos en `-SNAPSHOT` se publican sin el sufijo. `agendas` pasa a `0.2.0`, `cliente` a `1.4.0` e `it07` a `0.3.0`.

**Alternativas:** Publicar `0.4.0` y dejar la `1.0.0` para más adelante. Pendiente de registrar si el equipo valoró otras.

**Motivo:** Es la primera versión que reúne todo el alcance del proyecto y se entrega al cierre de Transición (D-013). Los módulos que cambiaron suben su versión menor porque añaden funcionalidad sin romper sus contratos.

**Consecuencias:** El POM padre de `develop` pasará a `1.1.0-SNAPSHOT` tras publicar. Hay que actualizar la tabla de iteraciones y el acta con el cierre.

## D-040 · Formulario web para el alta de pacientes

**Fecha:** 16/11 · It. 4 · Acta: 30/11

**Renumerada:** 15/12. Se aprobó en el acta del 30/11 como D-009, número que ya tenía «Reparto de los casos de uso». Pasa a D-040, el siguiente identificador libre teniendo en cuenta todas las ramas (de D-031 a D-039 ya estaban asignadas), sin cambios en su contenido.

**Contexto:** El enunciado pide acceso web y el CU20 necesita una pantalla desde la que Admisión pueda dar de alta a un paciente.

**Decisión:** Implementar el formulario del CU20 en HTML. El navegador enviará los datos al servidor y Java procesará el alta con el servicio `AltaPaciente`.

**Alternativas:** Crear una pantalla de escritorio en Java con Swing o usar un formulario HTML con envío gestionado por JavaScript.

**Motivo:** Un formulario HTML permite realizar el alta desde el navegador, aprovecha el servicio Java existente y basta para enviar los datos y mostrar el resultado.

**Consecuencias:** Hay que crear el formulario, conectarlo al servicio del servidor y comprobar desde el navegador el alta válida, los datos inválidos y el DNI duplicado.

## D-041 · Alinear las versiones de los módulos con la release 1.0.0

**Fecha:** 15/12 · It. 14 · Acta: pendiente

**Contexto:** D-039 fija la publicación del producto como `1.0.0`. Según D-005, cada módulo conserva su propia versión SemVer, por lo que la release incluiría módulos en versiones `0.x` (`integracion`, `agendas`, `it03`, `it05`, `it06`, `it07`, `it09`, `it10`, `it11`, `it12` e `it13`) junto a `servidor` en `1.2.0` y `cliente` en `1.4.0`.

**Decisión:** Todos los módulos se publican en la v1.0.0 con versión `1.0.0` o superior. Los módulos con versión inferior a `1.0.0` pasan a `1.0.0`. `servidor` (`1.2.0`) y `cliente` (`1.4.0`) conservan su versión. Se alinean con las nuevas versiones todas las dependencias internas entre módulos. El cambio se integra en `develop` mediante un PR `chore/` antes de crear `release/1.0.0`. D-039 queda modificada en lo referente a las versiones de `agendas` e `it07`. D-005 se mantiene: cada módulo sigue versionándose de forma independiente a partir de esta release.

**Alternativas:** Mantener las versiones de los módulos fijadas en D-039. Poner todos los módulos exactamente en `1.0.0`, incluidos `servidor` y `cliente`.

**Motivo:** La v1.0.0 es la primera versión que reúne todo el alcance del proyecto, así que todos sus componentes se consideran estables y con contratos públicos fijados, que es lo que indica una versión mayor `1` en SemVer. No se bajan `servidor` ni `cliente` a `1.0.0` porque ya se publicaron versiones superiores y su número retrocedería. Hacer el cambio antes de crear la rama de release respeta el procedimiento docente, que limita esa rama a quitar el `-SNAPSHOT` y a correcciones de última hora.

**Consecuencias:** El PR `chore/` del paso previo modifica el `<version>` propio de once módulos y las dependencias internas que los referencian. `release/1.0.0` solo cambia el POM padre y las referencias `<parent>` de `0.4.0-SNAPSHOT` a `1.0.0`. Tras publicar, el POM padre de `develop` pasa a `1.1.0-SNAPSHOT` y los módulos conservan su versión. La Release de GitHub incluye la tabla de versiones de los módulos. Hay que registrar la decisión en el acta.
