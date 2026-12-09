package es.uclm.esi.iso2.informes;

@FunctionalInterface
public interface AccesoAsistencial {
    boolean tieneAcceso(String idMedico, String dniPaciente);
}
