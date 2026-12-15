# ISO26-ISO2-3C1.01 · Sistema Integral de Gestión de Radiodiagnóstico e Imagen Médica

Proyecto de laboratorio de Ingeniería de Software II (curso 26/27, grupo 3C1.01, UCLM). Es un sistema cliente-servidor para gestionar el servicio de radiodiagnóstico de un centro sanitario: citas, solicitud de pruebas, agendas, informes e imágenes, estadísticas, administración e integración con SSO, HCE, admisión y RIS/PACS. Define 41 requisitos funcionales, uno por caso de uso (CU01 a CU41), repartidos en 13 iteraciones de desarrollo más las iteraciones 0 (inicio) y 14 (integración, despliegue y manual). Entrega: 15/12.

## Equipo

| Nombre | Rol |
|---|---|
| Iván Mozos Cabañas | Coordinador del equipo |
| Álvaro García Alonso | Ingeniero de casos de uso |
| Carlos González Navarro | Analista de sistemas |
| Miguel Ángel Molina Soto | Arquitecto |
| Rodrigo Nieto de la Mata | Ingeniero de pruebas |
| Javier Sánchez-Bermejo Raez | Diseñador de interfaces |

El reparto de los 41 casos de uso por persona está en [`docs/reparto-casos-de-uso.md`](docs/reparto-casos-de-uso.md).

## Estructura del repositorio

Proyecto Maven multimódulo: el `pom.xml` padre (`es.uclm.esi.iso2:radiodiagnostico`) agrupa los módulos y centraliza versiones, Surefire, JaCoCo y Maven Site.

| Ruta | Contenido |
|---|---|
| `servidor/` | Servicios HTTP de pacientes (CU20–CU22), roles y permisos (CU34) y configuración de parámetros (CU33) |
| `cliente/` | Pantallas JavaFX de todos los perfiles: citas del paciente (CU01–CU04), incidencias y encuestas (CU09), historial y seguimientos del paciente (CU08, CU10), solicitudes y seguimientos del médico (CU11–CU13), informes e imágenes (CU16), estadísticas (CU19, CU41), pacientes (CU20–CU22), prioridades (CU28), informes de gestión (CU30–CU32), configuración (CU33), roles y permisos (CU34) y auditoría de accesos clínicos (CU36) |
| `integracion/` | Interfaces y simulaciones de SSO, HCE, admisión y RIS/PACS (CU37 a CU40) |
| `agendas/` | Consulta de agendas disponibles (CU14), agendas de los médicos por día (CU26) y listas de espera (CU27) |
| `it03/` | Auditoría inmutable de actividades (CU35) y accesos a datos clínicos (CU36) |
| `it05/` | Asignación, reprogramación y cancelación de citas (CU23–CU25), prioridades de las pruebas (CU28) y huecos de agenda (CU29) |
| `it06/` | Consulta, confirmación y solicitudes de cambio o cancelación de citas del paciente (CU01–CU04) |
| `it07/` | Solicitud de pruebas diagnósticas (CU11), seguimientos periódicos (CU12) y consulta del estado de las solicitudes (CU13) |
| `it09/` | Recordatorios de citas (CU05), avisos de preparación previa (CU06), disponibilidad de informes (CU07) e incidencias y encuestas (CU09) |
| `it10/` | Realización e informes clínicos: creación de informes (CU15), consulta de informes e imágenes con auditoría de accesos (CU16), registro de la realización (CU17) e incidencias durante la prueba (CU18) |
| `it11/` | Historial de pruebas realizadas (CU08) y pruebas de seguimiento del paciente (CU10) |
| `it12/` | Informes de ocupación de agendas (CU30), tiempos de espera (CU31) y cancelaciones (CU32), con su servidor HTTP y pantallas JavaFX en `cliente/informes` |
| `it13/` | Estadísticas de las solicitudes del médico (CU19) y estadísticas globales (CU41) |
| `docs/` | Reparto de casos de uso, diagramas de casos de uso y pruebas documentadas |
| `DECISIONS.md` | Registro de decisiones del proyecto |
| `.github/` | Plantilla de issues y workflow de integración continua |

D-005 prevé un módulo Maven por iteración. D-013 registra las versiones incluidas en la entrega `0.1.0`.

## Tecnologías

- Java 21 y Maven.
- JUnit (Jupiter) para las pruebas; JaCoCo exige al menos un 75 % de cobertura de líneas por módulo.
- JavaFX 21 para las interfaces gráficas (D-011); las pruebas de ventana usan Monocle sin pantalla.
- GitHub Actions: ejecuta `mvn -B verify` con Java 21 en cada push y pull request a `main` y `develop`.
- No se usa base de datos: el código actual no depende de MySQL ni de JDBC.

## Compilar y probar

Requiere JDK 21 y Maven.

```bash
mvn -B verify                              # compila todos los módulos y pasa las pruebas
mvn clean install site site:stage          # informes de pruebas y cobertura en target/staging (D-008)
```

## Ejecutar

Para ejecutar el alta de pacientes (CU20), usa dos terminales desde la raíz:

```powershell
mvn -B install
java -cp "servidor\target\classes;integracion\target\classes" pacientes.web.ServidorAdmision   # terminal 1
mvn -pl cliente javafx:run                                                                     # terminal 2
```

Sin `-Djavafx.mainClass`, `javafx:run` abre la pantalla de admisión. Las demás pantallas se eligen con esa propiedad, como se indica en cada apartado.

El cliente envía las altas a `http://127.0.0.1:8080/pacientes`. El guion de comprobación manual está en [`docs/pruebas/CU20-javafx.md`](docs/pruebas/CU20-javafx.md). El módulo `integracion` es una biblioteca con simulaciones y no tiene punto de entrada.

### Informe de ocupación de agendas (CU30)

```powershell
mvn -B -pl it12 -am package
java -cp "it12\target\classes;integracion\target\classes" es.uclm.esi.iso2.informes.ServidorInformes
mvn -pl cliente javafx:run "-Djavafx.mainClass=informes.AplicacionInformesOcupacion"    # otra terminal
```

La pantalla consulta `http://127.0.0.1:8085/informes/ocupacion` con el usuario simulado `administrativo-demo` (personal administrativo). El servidor trae tres agendas de demostración con franjas en las dos semanas anteriores y posteriores al día de hoy. «Exportar CSV» guarda el informe mostrado.

### Informe de tiempos de espera (CU31)

Con el mismo servidor de informes arrancado:

```powershell
mvn -pl cliente javafx:run "-Djavafx.mainClass=informes.AplicacionInformesEsperas"
```

La pantalla consulta `http://127.0.0.1:8085/informes/esperas` con el mismo usuario simulado. Muestra cuántas solicitudes hay en el periodo, cuántas tienen cita y la espera media y máxima en días. El tipo de prueba es opcional; si se deja vacío, cuenta todos. El servidor trae 30 solicitudes de demostración del último mes de TAC, resonancia y ecografía, algunas todavía sin cita.

### Informe de cancelaciones (CU32)

Con el mismo servidor de informes arrancado:

```powershell
mvn -pl cliente javafx:run "-Djavafx.mainClass=informes.AplicacionInformesCancelaciones"
```

La pantalla consulta `http://127.0.0.1:8085/informes/cancelaciones` con el mismo usuario simulado y muestra, para el periodo elegido, cuántas citas se cancelaron por cada motivo y qué porcentaje del total supone. El servidor trae 24 cancelaciones de demostración del último mes con cuatro motivos.

### Visor de auditoría de accesos clínicos (CU36)

Desde la raíz del repositorio, prepara y arranca el servidor en una primera terminal:

```powershell
mvn -B -pl it03 -am package
java -cp "it03\target\classes;integracion\target\classes" auditoria.ServidorAccesosClinicos
```

El servidor incluye una HCE simulada con el paciente de ejemplo `12345678Z`. Para generar una traza consultando esa HCE —el servicio decide si autoriza y el cliente no envía ese resultado—, envía el POST desde otra terminal:

```powershell
Invoke-WebRequest -Uri "http://127.0.0.1:8084/accesos-clinicos" -Method Post -Headers @{ Authorization = "Bearer medico-demo" } -ContentType "application/x-www-form-urlencoded" -Body "paciente=12345678Z"
```

En una segunda terminal, arranca el visor JavaFX:

```powershell
mvn -pl cliente javafx:run "-Djavafx.mainClass=auditoria.AplicacionAccesosClinicos"
```

El visor consulta `http://127.0.0.1:8084/accesos-clinicos` con el usuario simulado `admin-demo`. Pulsa «Consultar accesos» para ver la traza creada por la consulta HCE.

### Solicitar pruebas (CU11) y ver su estado (CU13)

```powershell
mvn -B -pl it07 -am package
java -cp "it07\target\classes;integracion\target\classes" es.uclm.esi.iso2.solicitudes.ServidorSolicitudes
mvn -pl cliente javafx:run "-Djavafx.mainClass=solicitudes.AplicacionSolicitarPrueba"   # otra terminal
mvn -pl cliente javafx:run "-Djavafx.mainClass=solicitudes.AplicacionSolicitudes"       # estado de las solicitudes
```

Las dos pantallas usan `http://127.0.0.1:8087/solicitudes` con el médico simulado `medico-demo`. El paciente de ejemplo es `12345678Z`.

### Informes e imágenes de pacientes (CU16)

Desde la raíz del repositorio, prepara y arranca el servidor en una primera terminal:

```powershell
mvn -B -pl it10 -am package
java -cp "it10\target\classes;it07\target\classes;it03\target\classes;integracion\target\classes" es.uclm.esi.iso2.informes.consulta.ServidorInformes
```

El servidor incluye datos simulados: el médico `medico-demo` tiene relación asistencial con el paciente `12345678Z`, que tiene una radiografía con el informe finalizado y dos imágenes en RIS/PACS. En una segunda terminal, arranca la pantalla JavaFX:

```powershell
mvn -pl cliente javafx:run "-Djavafx.mainClass=informes.AplicacionInformes"
```

La pantalla consulta `http://127.0.0.1:8086/informes` como `medico-demo`. Escribe `12345678Z` y pulsa «Consultar» para ver el informe y sus imágenes. Cada consulta queda registrada en la auditoría de accesos clínicos (D-027 y D-029).

## Flujo de trabajo con Git

- Las versiones se preparan en `release/<versión>` a partir de `develop` y se integran en `main` mediante un PR. La etiqueta se crea sobre el commit integrado en `main`.
- `develop` es la rama de integración: no se trabaja en ella directamente.
- Cada caso de uso se desarrolla en una rama `feature/CU<número>` (por ejemplo `feature/CU11`) que sale de `develop`, una rama por caso de uso; también se usan `docs/<descripción>` y `chore/<descripción>`.
- Los errores encontrados en código ya integrado en `develop` se corrigen en una rama `bugfix/<descripción>` que sale de `develop` y vuelve a `develop` mediante PR. Los errores detectados al probar una feature se corrigen en la propia rama `feature/`. Las correcciones de una versión ya publicada usan `hotfix/<versión>`, que sale de `main` y se integra en `main` y en `develop`.
- Todo entra en `develop` mediante pull request con el check de Maven en verde y al menos un revisor distinto del autor.
- Commits con el formato `tipo: descripción (#n)`, donde `n` es el issue; tipos: `feat`, `fix`, `docs`, `ci`, `test`, `refactor`, `merge`.
- Hay un issue por caso de uso.

El detalle está en la página Plan de gestión de configuración de la wiki, que figura como borrador pendiente de aprobar en acta.

## Estado

- Iteración 0 (estructura Maven, plantilla de issues, decisiones y plan de configuración): completada según D-006.
- Replanificación (D-006): iteraciones 1 a 13 entre el 16/11 y el 11/12; iteración 14 hasta el 14/12.
- La versión `0.1.0` incluye las integraciones simuladas (CU37 a CU40), el alta de pacientes (CU20), la gestión de roles y permisos (CU34), la solicitud de pruebas diagnósticas (CU11) y el informe de ocupación de agendas (CU30).
- Las versiones `0.2.0` y `0.3.0` están publicadas en las [Releases](https://github.com/ivanmc28/ISO26-ISO2-3C1.01/releases) del repositorio.
- Los 41 casos de uso están implementados y probados en `develop` y se publicarán en la versión `1.0.0` (D-039), con todos los módulos en `1.0.0` o superior (D-041). Las notificaciones (CU05–CU07), las agendas y listas de espera (CU14, CU26, CU27), la gestión de citas por admisión (CU23–CU25, CU29), la creación de informes, la realización y las incidencias de la prueba (CU15, CU17, CU18) y la auditoría de actividades (CU35) funcionan como servicios, sin pantalla JavaFX.
- Iteración 14: integración, despliegue y manual de usuario en curso.

## Documentación y seguimiento

- [Wiki del proyecto](https://github.com/ivanmc28/ISO26-ISO2-3C1.01/wiki): actas, planificación, equipo y roles, plan de gestión de configuración, requisitos y casos de uso.
- [Manual de usuario](https://github.com/ivanmc28/ISO26-ISO2-3C1.01/wiki/Manual-de-usuario) y [Guía de despliegue](https://github.com/ivanmc28/ISO26-ISO2-3C1.01/wiki/Gu%C3%ADa-de-despliegue): uso de cada pantalla por perfil y cómo compilar, arrancar los servidores y abrir las pantallas JavaFX.
- [`DECISIONS.md`](DECISIONS.md): decisiones con contexto, alternativas y consecuencias.
- [Issues del repositorio](https://github.com/ivanmc28/ISO26-ISO2-3C1.01/issues): un issue por caso de uso, agrupados por iteración.

## Mis citas (CU01–CU04)

```powershell
mvn -B -pl it06 -am package
java -cp "it06\target\classes;it05\target\classes;it07\target\classes;agendas\target\classes;servidor\target\classes;integracion\target\classes" es.uclm.esi.iso2.citas.paciente.ServidorMisCitas
mvn -pl cliente javafx:run "-Djavafx.mainClass=miscitas.AplicacionMisCitas"    # otra terminal
```

## Estadísticas (CU19, CU41)

```powershell
mvn -B -pl it13 -am package
java -cp "it13\target\classes;it05\target\classes;it07\target\classes;agendas\target\classes;servidor\target\classes;integracion\target\classes" es.uclm.esi.iso2.estadisticas.ServidorEstadisticas
mvn -pl cliente javafx:run "-Djavafx.mainClass=estadisticas.AplicacionEstadisticas"                      # médico
mvn -pl cliente javafx:run "-Djavafx.mainClass=estadisticas.AplicacionEstadisticas" "-Djavafx.args=admin"   # administrador
```

## Incidencias y encuestas (CU09)

```powershell
mvn -B -pl it09 -am package
mvn -pl cliente javafx:run "-Djavafx.mainClass=opiniones.AplicacionOpiniones"
```

El servidor se arranca con la clase `es.uclm.esi.iso2.opiniones.ServidorOpiniones` (puerto 8091).
