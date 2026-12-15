# Issue #86 · Jornadas, filtros de agenda y tiempos de espera (`agendas`, `it05`)

## Requisitos

Seguimiento de la revisión de la PR #62 ([issue #86](https://github.com/ivanmc28/ISO26-ISO2-3C1.01/issues/86)). Corrección en la rama `bugfix/86-agendas-jornadas-filtros-espera`, que sale de `develop`.

- **CU26** ([#38](https://github.com/ivanmc28/ISO26-ISO2-3C1.01/issues/38)): rechazar cualquier cambio de jornada que deje una cita activa fuera del nuevo horario y conservar la jornada anterior. Rechazar la eliminación de una jornada con citas activas (D-020).
- **CU14** ([#37](https://github.com/ivanmc28/ISO26-ISO2-3C1.01/issues/37)): consultar huecos libres por tipo de prueba y fecha.
- **CU27** ([#39](https://github.com/ivanmc28/ISO26-ISO2-3C1.01/issues/39)): mostrar los días transcurridos desde `fechaSolicitud` hasta la fecha de consulta para cada entrada.

## Diseño

- `CitasActivas` (paquete `jornadas`): puerto que devuelve los intervalos de las citas activas de un médico en un día. `JornadasEnMemoria` lo recibe en el constructor; el constructor sin argumentos usa `CitasActivas.NINGUNA`. `definir` lanza `IllegalStateException` si alguna cita activa empieza antes o termina después de la nueva jornada; `eliminar` lanza `IllegalStateException` si la jornada existe y tiene citas activas. En ambos casos la jornada anterior se conserva. La comprobación y el cambio se ejecutan dentro de `CitasActivas.conCitas`, para que un registro compartido los haga bajo su bloqueo.
- `RegistroCitasEnMemoria` (`it05`) implementa `CitasActivas`: las citas canceladas se retiran del registro, así que las que quedan son las activas. `ServiciosCitas` y `ServiciosCitas.conListaEspera` admiten un registro creado fuera para compartirlo con `new JornadasEnMemoria(registro)`; `ServidorPrioridades` ya lo hace. Los constructores anteriores se conservan.
- Orden de bloqueo: registro de citas → jornadas, el mismo de `ServiciosCitas.reprogramar`. `AsignacionCitas` pasa a leer la jornada dentro del bloqueo del registro; antes la leía fuera y un cambio de jornada podía colarse entre la lectura y el registro de la cita.
- `HuecosLibresSimulado.agregar(Hueco, String tipo)` registra el tipo de prueba del hueco y `huecosLibresPorTipo` lo filtra. `ConsultaAgendasImpl.consultarDisponiblesPorTipo` ya filtraba por fecha y jornada.
- `EntradaEspera.diasEspera(LocalDate)` devuelve los días naturales entre `fechaSolicitud` y la fecha de consulta. Una fecha de consulta nula o anterior a la solicitud es inválida. `ServicioListaEspera.listarConEspera` devuelve cada entrada con sus días (`EntradaConEspera`), en el orden de `listar`.

## Tabla de casos

| ID | Requisito | Método o escenario | Entradas y precondiciones | Resultado esperado | Técnica |
|---|---|---|---|---|---|
| CP86-01 | CU26 | `definir` (cambio) | Jornada m1 9:00–14:00; cita activa 10:00–11:00; nueva jornada según la tabla de combinaciones | Se acepta si inicio ≤ 10:00 y fin ≥ 11:00; si no, `IllegalStateException` y se conserva 9:00–14:00 | Valores límite (±1 min en inicio y fin de la cita) |
| CP86-02 | CU26 | `definir` (cambio válido amplio) | Cita 10:00–11:00; nueva jornada 8:00–15:00 | Se guarda la nueva jornada | Clase de equivalencia válida |
| CP86-03 | CU26 | `definir` (cambio inválido) | Cita 10:00–11:00; nueva jornada 15:00–20:00 | `IllegalStateException` con mensaje del contrato; se conserva 9:00–14:00 | Clase de equivalencia inválida |
| CP86-04 | CU26 | `definir` con dos citas | Citas 9:00–10:00 y 13:00–14:00; nueva jornada 9:00–13:30 | Rechazo aunque la primera cita quepa; se conserva la anterior | Conjetura de errores (comprobar solo la primera cita) |
| CP86-05 | CU26 | `definir` nueva sin previa | Sin jornada; cita activa 10:00–11:00; jornada 12:00–14:00 | Rechazo y el médico sigue sin jornada | Conjetura de errores (validar solo reemplazos) |
| CP86-06 | CU26 | `definir` con citas de otro médico u otro día | Cita de m2 el mismo día y de m1 al día siguiente, ambas 10:00–11:00; jornada m1 12:00–14:00 | Se acepta | Conjetura de errores (consultar médico o fecha equivocados) |
| CP86-07 | CU26 | `eliminar` con citas activas | Jornada m1 con cita 10:00–11:00 | `IllegalStateException`; la jornada sigue disponible | Clase de equivalencia inválida |
| CP86-08 | CU26 | `eliminar` sin citas activas | Jornada m1; citas solo de m2 | `true` y la jornada desaparece | Clase válida y conjetura de errores |
| CP86-09 | CU26 | Constructor | `CitasActivas` nulo | `NullPointerException` | Clase inválida |
| CP86-10 | CU14 | `consultarDisponiblesPorTipo` | Mismo día: Resonancia m1 11:00–12:00, Resonancia m2 9:00–10:00, TAC m1 9:00–10:00 | Resonancia → m2 9:00, m1 11:00; TAC → solo su hueco | Clases de equivalencia (tipos distintos en una fecha) |
| CP86-11 | CU14 | Combinación sin resultados | Tipo existente en otra fecha; tipo inexistente en la fecha | Lista vacía | Clase válida sin resultados |
| CP86-12 | CU14 | Hueco del tipo fuera de jornada o sin jornada | Resonancia m1 15:00–16:00 (jornada hasta 14:00); Resonancia m3 sin jornada | Se excluyen | Conjetura de errores (filtrar solo por tipo) |
| CP86-13 | CU14 | Tipo con espacios | `" TAC "` | Devuelve el hueco TAC | Conjetura de errores |
| CP86-14 | CU14 | Entradas inválidas | Tipo vacío o nulo, fecha nula, tipo de hueco vacío al registrar; paciente consulta | `IllegalArgumentException`; `AccesoDenegadoException` | Clases inválidas |
| CP86-15 | CU27 | `diasEspera` | Solicitud 01/12/2026; consulta 01/12, 02/12, 31/12, 05/01/2027 | 0, 1, 30, 35 | Valor límite (0, 1) y equivalencia (varios días, cambio de año) |
| CP86-16 | CU27 | `diasEspera` inválido | Consulta 30/11/2026 (un día antes) o nula | `IllegalArgumentException` | Valor límite inferior (−1) |
| CP86-17 | CU27 | `listarConEspera` | Entrada de hoy y entrada de hace 10 días; consulta hoy | Cada entrada con 0 y 10 días, en el orden de `listar` | Equivalencia y conjetura (asociar días a otra entrada) |
| CP86-18 | CU27 | `listarConEspera` inválido | Médico consulta; fecha nula | `AccesoDenegadoException`; `IllegalArgumentException` | Clases inválidas |
| CP86-19 | CU26 + CU23 | Cambio de jornada con una cita asignada en `it05` | Cita 10:00–11:00; jornadas 12:00–15:00 y 10:00–11:00 | Rechazo conservando 8:00–15:00 y la cita; después se acepta 10:00–11:00 (límite exacto) | Integración y valores límite |
| CP86-20 | CU26 + CU25 | Eliminar con cita y tras cancelarla | Cita 10:00–11:00 | Rechazo; tras cancelar, `true` | Integración y conjetura (contar canceladas como activas) |
| CP86-21 | CU26 + CU24 | Cambio tras reprogramar a 13:00–14:00 | Jornadas 8:00–12:00 y 12:00–15:00 | Rechazo de la primera y aceptación de la segunda | Conjetura de errores (usar el hueco anterior) |
| CP86-22 | CU26 | `RegistroCitasEnMemoria.de` | Médico y día con cita; otro médico; otro día | Solo la cita del médico y día pedidos | Clases de equivalencia |
| CP86-23 | CU26 | `conCitas` del registro | Operación que comprueba el bloqueo | Se ejecuta con el bloqueo del registro y lo libera al terminar | Conjetura de errores (condición de carrera) |
| CP86-24 | CU26 | `ServiciosCitas` con registro nulo | `null` | `NullPointerException` | Clase inválida |

## Combinaciones

- **CP86-01** combina dos parámetros: inicio de la nueva jornada ∈ {9:59, 10:00, 10:01} y fin ∈ {10:59, 11:00, 11:01}, con una cita 10:00–11:00. Con dos parámetros, **pairwise** equivale al producto completo: 9 combinaciones, todas admisibles porque el inicio siempre es anterior al fin. Se eligen todas porque cada límite debe probarse junto con el otro extremo dentro y fuera de la cita.

| Inicio | Fin | Resultado |
|---|---|---|
| 9:59 | 10:59 | Rechazo |
| 9:59 | 11:00 | Aceptado |
| 9:59 | 11:01 | Aceptado |
| 10:00 | 10:59 | Rechazo |
| 10:00 | 11:00 | Aceptado |
| 10:00 | 11:01 | Aceptado |
| 10:01 | 10:59 | Rechazo |
| 10:01 | 11:00 | Rechazo |
| 10:01 | 11:01 | Rechazo |

- **CP86-10 a CP86-13** varían tipo y fecha: se usa **each use**, porque las reglas son independientes (filtro por tipo, por fecha y por jornada) y cada valor aparece en al menos un caso.
- **CP86-15 y CP86-16** solo varían la fecha de consulta: se prueban sus valores directamente.

## Implementación

`JornadasEnMemoriaTest`, `ConsultaAgendasImplTest`, `HuecosLibresSimuladoTest`, `EntradaEsperaTest` y `ListaEsperaEnMemoriaTest` del módulo `agendas`, y `JornadasConCitasTest` de `it05`; cada prueba lleva su ID en el nombre visible.

## Resultados (14/12/2026, rama `bugfix/86-agendas-jornadas-filtros-espera`)

`mvn -B verify` desde la raíz: BUILD SUCCESS, sin fallos ni errores en ningún módulo.

| Módulo | Pruebas | Fallos | Errores | Líneas | Instrucciones | Ramas |
|---|---|---|---|---|---|---|
| `agendas` | 69 | 0 | 0 | 91,8 % | 92,3 % | 89,8 % |
| `it05` | 61 | 0 | 0 | 89,8 % | 89,7 % | 79,1 % |

## Pendiente

- Versión del módulo `agendas` (`0.1.0`): cambia el código sin cambiar de versión, pendiente del criterio del equipo. `it05` está en `0.2.0-SNAPSHOT`.
- Ninguna pantalla define ni elimina jornadas todavía: la regla se aplica en el servicio.
