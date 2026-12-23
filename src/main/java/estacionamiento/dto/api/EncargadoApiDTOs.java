package estacionamiento.dto.api;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import estacionamiento.domain.EstadoReserva;
import estacionamiento.domain.Lugar;
import estacionamiento.domain.Reserva;
import estacionamiento.domain.Suscripcion;

/**
 * DTOs planos para el panel operativo del encargado y control de barrera ({@code /api/v1/encargado/*}).
 */
public final class EncargadoApiDTOs {

    private EncargadoApiDTOs() {}

    public static class ReservaEncargadoDTO {
        private String patente;
        private Integer numeroUsuario;
        private String nombreCliente;
        private Integer numeroTipoEstadia;
        private String descripcionTipoEstadia;
        private LocalDateTime fechaDesde;
        private LocalDateTime fechaHastaTentativa;
        private LocalDateTime fechaHastaReal;
        private String estado;
        private Integer codigoLugar;
        private Integer numeroPiso;
        private Integer idPagoSenia;
        private String estadoPagoSenia;
        private BigDecimal montoSenia;
        private Integer idPagoSaldo;
        private String estadoPagoSaldo;
        private BigDecimal montoSaldo;

        public static ReservaEncargadoDTO fromEntity(Reserva r) {
            if (r == null) return null;
            ReservaEncargadoDTO dto = new ReservaEncargadoDTO();
            if (r.getId() != null) {
                dto.patente = r.getId().getPatenteVehiculo();
                dto.numeroUsuario = r.getId().getNumeroUsuario();
                dto.numeroTipoEstadia = r.getId().getNumeroTipoEstadia();
                dto.fechaDesde = r.getId().getFechaDesde();
            }
            if (r.getUsuario() != null) {
                dto.nombreCliente = r.getUsuario().getNombre() + " " + r.getUsuario().getApellido();
            }
            if (r.getTipoEstadia() != null) {
                dto.descripcionTipoEstadia = r.getTipoEstadia().getDescripcion();
            }
            dto.fechaHastaTentativa = r.getFechaHastaTentativa();
            dto.fechaHastaReal = r.getFechaHastaReal();
            dto.estado = r.getEstado() != null ? r.getEstado().name() : null;
            if (r.getLugar() != null) {
                dto.codigoLugar = r.getLugar().getCodigo();
                dto.numeroPiso = r.getLugar().getNumeroPiso();
            }
            if (r.getPagoSenia() != null) {
                dto.idPagoSenia = r.getPagoSenia().getNumero();
                dto.estadoPagoSenia = r.getPagoSenia().getEstado() != null ? r.getPagoSenia().getEstado().name() : null;
                dto.montoSenia = r.getPagoSenia().getMonto();
            }
            if (r.getPagoSaldo() != null) {
                dto.idPagoSaldo = r.getPagoSaldo().getNumero();
                dto.estadoPagoSaldo = r.getPagoSaldo().getEstado() != null ? r.getPagoSaldo().getEstado().name() : null;
                dto.montoSaldo = r.getPagoSaldo().getMonto();
            }
            return dto;
        }
    }

    public static class BoxEstadoDTO {
        private Integer codigo;
        private int numeroPiso;
        private String descripcion;
        private boolean activo;
        private String estadoOperativo; // LIBRE | RESERVADO | OCUPADO | SALIDA_PARCIAL | MENSUALISTA | INACTIVO
        private String patenteActual;
        private String titularActual;
        private LocalDateTime ocupadoHasta;

        public static BoxEstadoDTO from(Lugar l, Reserva ocupacionFisica, Reserva reservaPendiente, Suscripcion mensualista) {
            BoxEstadoDTO dto = new BoxEstadoDTO();
            dto.codigo = l.getCodigo();
            dto.numeroPiso = l.getNumeroPiso();
            dto.descripcion = l.getDescripcion();
            boolean inactivo = l.getFechaBaja() != null || "Inactivo".equalsIgnoreCase(l.getDescripcion());
            dto.activo = !inactivo;

            if (inactivo) {
                dto.estadoOperativo = "INACTIVO";
            } else if (mensualista != null) {
                dto.estadoOperativo = "MENSUALISTA";
                if (mensualista.getUsuario() != null) {
                    dto.titularActual = mensualista.getUsuario().getNombre() + " " + mensualista.getUsuario().getApellido();
                }
                dto.ocupadoHasta = mensualista.getFechaHasta();
            } else if (ocupacionFisica != null) {
                dto.estadoOperativo = (ocupacionFisica.getEstado() == EstadoReserva.SALIDA_PARCIAL)
                        ? "SALIDA_PARCIAL"
                        : "OCUPADO";
                dto.patenteActual = ocupacionFisica.getId() != null ? ocupacionFisica.getId().getPatenteVehiculo() : null;
                if (ocupacionFisica.getUsuario() != null) {
                    dto.titularActual = ocupacionFisica.getUsuario().getNombre() + " " + ocupacionFisica.getUsuario().getApellido();
                }
                dto.ocupadoHasta = ocupacionFisica.getFechaHastaTentativa();
            } else if (reservaPendiente != null) {
                dto.estadoOperativo = "RESERVADO";
                dto.patenteActual = reservaPendiente.getId() != null ? reservaPendiente.getId().getPatenteVehiculo() : null;
                if (reservaPendiente.getUsuario() != null) {
                    dto.titularActual = reservaPendiente.getUsuario().getNombre() + " " + reservaPendiente.getUsuario().getApellido();
                }
                dto.ocupadoHasta = reservaPendiente.getFechaHastaTentativa();
            } else {
                dto.estadoOperativo = "LIBRE";
            }
            return dto;
        }
    }
}
