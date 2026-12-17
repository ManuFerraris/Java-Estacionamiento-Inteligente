package estacionamiento.dto.api;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import estacionamiento.domain.PagoSuscripcion;
import estacionamiento.domain.Suscripcion;
import estacionamiento.domain.Vehiculo;
import estacionamiento.dto.PoliticaReservaPlanDTO;
import estacionamiento.util.QrSignatureUtil;

public class MiPlanApiDTO {

    public static class PagoSuscripcionResumenDTO {
        private Integer id;
        private BigDecimal monto;
        private String estado;
        private LocalDateTime fechaHoraEmision;

        public PagoSuscripcionResumenDTO(PagoSuscripcion p) {
            this.id = p.getId();
            this.monto = p.getMonto();
            this.estado = (p.getEstado() != null) ? p.getEstado().name() : null;
            this.fechaHoraEmision = p.getFechaHoraEmision();
        }

        public Integer getId() {
            return id;
        }

        public BigDecimal getMonto() {
            return monto;
        }

        public String getEstado() {
            return estado;
        }

        public LocalDateTime getFechaHoraEmision() {
            return fechaHoraEmision;
        }
    }

    private boolean tieneSuscripcionActiva;
    private Integer codigoPlan;
    private String nombrePlan;
    private String estado;
    private LocalDateTime fechaDesde;
    private LocalDateTime fechaHasta;
    private String planSiguiente;
    private boolean incluyeBoxMensual;
    private Integer codigoCocheraFija;
    private String nombreCocheraFija;
    private Integer codigoLugarFijo;
    private PoliticaReservaPlanDTO politicaReserva;
    private List<PagoSuscripcionResumenDTO> pagosPendientes = new ArrayList<>();
    private Map<String, String> qrsMensualistaPorPatente = new LinkedHashMap<>();

    public static MiPlanApiDTO construir(
            Suscripcion activa,
            PoliticaReservaPlanDTO politicaReserva,
            List<PagoSuscripcion> pendientes,
            List<Vehiculo> vehiculos) {
        MiPlanApiDTO dto = new MiPlanApiDTO();
        dto.politicaReserva = politicaReserva;

        if (pendientes != null) {
            for (PagoSuscripcion p : pendientes) {
                dto.pagosPendientes.add(new PagoSuscripcionResumenDTO(p));
            }
        }

        if (activa != null) {
            dto.tieneSuscripcionActiva = true;
            dto.estado = (activa.getEstado() != null) ? activa.getEstado().name() : null;
            if (activa.getId() != null) {
                dto.fechaDesde = activa.getId().getFechaDesde();
            }
            dto.fechaHasta = activa.getFechaHasta();
            if (activa.getTipoPlan() != null) {
                dto.codigoPlan = activa.getTipoPlan().getCodigo();
                dto.nombrePlan = activa.getTipoPlan().getNombre();
                dto.incluyeBoxMensual = activa.getTipoPlan().isIncluyeBoxMensual();
            }
            if (activa.getTipoPlanSiguiente() != null) {
                dto.planSiguiente = activa.getTipoPlanSiguiente().getNombre();
            }
            if (activa.getCocheraFija() != null) {
                dto.codigoCocheraFija = activa.getCocheraFija().getCodigo();
                dto.nombreCocheraFija = activa.getCocheraFija().getNombre();
            }
            if (activa.getLugarFijo() != null) {
                dto.codigoLugarFijo = activa.getLugarFijo().getCodigo();
            }

            if (activa.getId() != null && activa.getCocheraFija() != null && activa.getLugarFijo() != null
                    && vehiculos != null) {
                for (Vehiculo v : vehiculos) {
                    if (v != null && v.getPatente() != null && !v.getPatente().trim().isEmpty()) {
                        dto.qrsMensualistaPorPatente.put(
                            v.getPatente(),
                            QrSignatureUtil.firmarQrMensualista(
                                activa.getId().getNumero(),
                                activa.getId().getCodigo(),
                                v.getPatente()
                            )
                        );
                    }
                }
            }
        }

        return dto;
    }

    public boolean isTieneSuscripcionActiva() {
        return tieneSuscripcionActiva;
    }

    public Integer getCodigoPlan() {
        return codigoPlan;
    }

    public String getNombrePlan() {
        return nombrePlan;
    }

    public String getEstado() {
        return estado;
    }

    public LocalDateTime getFechaDesde() {
        return fechaDesde;
    }

    public LocalDateTime getFechaHasta() {
        return fechaHasta;
    }

    public String getPlanSiguiente() {
        return planSiguiente;
    }

    public boolean isIncluyeBoxMensual() {
        return incluyeBoxMensual;
    }

    public Integer getCodigoCocheraFija() {
        return codigoCocheraFija;
    }

    public String getNombreCocheraFija() {
        return nombreCocheraFija;
    }

    public Integer getCodigoLugarFijo() {
        return codigoLugarFijo;
    }

    public PoliticaReservaPlanDTO getPoliticaReserva() {
        return politicaReserva;
    }

    public List<PagoSuscripcionResumenDTO> getPagosPendientes() {
        return pagosPendientes;
    }

    public Map<String, String> getQrsMensualistaPorPatente() {
        return qrsMensualistaPorPatente;
    }
}
