package estacionamiento.dto.api;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import estacionamiento.domain.AsignacionCochera;
import estacionamiento.domain.Beneficio;
import estacionamiento.domain.Cochera;
import estacionamiento.domain.Lugar;
import estacionamiento.domain.PagoSuscripcion;
import estacionamiento.domain.PrecioHistoricoTP;
import estacionamiento.domain.PrecioHistoricoTV;
import estacionamiento.domain.Suscripcion;
import estacionamiento.domain.TipoEstadia;
import estacionamiento.domain.TipoPlan;
import estacionamiento.domain.TipoVehiculo;
import estacionamiento.domain.Usuario;

/**
 * DTOs planos (sin proxies Hibernate ni credenciales) para los endpoints {@code /api/v1/oficina/*}.
 */
public final class OficinaApiDTOs {

    private OficinaApiDTOs() {}

    public static class UsuarioOficinaDTO {
        private Integer numero;
        private String nombre;
        private String apellido;
        private String nombreUsuario;
        private String mail;
        private String mailRecuperacion;
        private String direccion;
        private String numeroTelefono;
        private String rol;
        private LocalDate fechaBaja;
        private boolean activo;

        public static UsuarioOficinaDTO fromEntity(Usuario u) {
            if (u == null) return null;
            UsuarioOficinaDTO dto = new UsuarioOficinaDTO();
            dto.numero = u.getNumero();
            dto.nombre = u.getNombre();
            dto.apellido = u.getApellido();
            dto.nombreUsuario = u.getNombreUsuario();
            dto.mail = u.getMail();
            dto.mailRecuperacion = u.getMailRecuperacion();
            dto.direccion = u.getDireccion();
            dto.numeroTelefono = u.getNumeroTelefono();
            dto.rol = u.getRol() != null ? u.getRol().name() : null;
            dto.fechaBaja = u.getFechaBaja();
            dto.activo = u.getFechaBaja() == null;
            return dto;
        }

        public Integer getNumero() { return numero; }
        public String getNombre() { return nombre; }
        public String getApellido() { return apellido; }
        public String getNombreUsuario() { return nombreUsuario; }
        public String getMail() { return mail; }
        public String getMailRecuperacion() { return mailRecuperacion; }
        public String getDireccion() { return direccion; }
        public String getNumeroTelefono() { return numeroTelefono; }
        public String getRol() { return rol; }
        public LocalDate getFechaBaja() { return fechaBaja; }
        public boolean isActivo() { return activo; }
    }

    public static class AsignacionOficinaDTO {
        private Integer numeroUsuario;
        private String nombreCompletoUsuario;
        private String nombreUsuario;
        private Integer codigoCochera;
        private String nombreCochera;
        private LocalDate fechaDesde;
        private LocalDate fechaHasta;

        public static AsignacionOficinaDTO fromEntity(AsignacionCochera a) {
            if (a == null) return null;
            AsignacionOficinaDTO dto = new AsignacionOficinaDTO();
            if (a.getUsuario() != null) {
                dto.numeroUsuario = a.getUsuario().getNumero();
                dto.nombreCompletoUsuario = a.getUsuario().getNombre() + " " + a.getUsuario().getApellido();
                dto.nombreUsuario = a.getUsuario().getNombreUsuario();
            } else if (a.getId() != null) {
                dto.numeroUsuario = a.getId().getNumeroUsuario();
            }
            if (a.getCochera() != null) {
                dto.codigoCochera = a.getCochera().getCodigo();
                dto.nombreCochera = a.getCochera().getNombre();
            } else if (a.getId() != null) {
                dto.codigoCochera = a.getId().getCodigoCochera();
            }
            dto.fechaDesde = a.getId() != null ? a.getId().getFechaDesde() : null;
            dto.fechaHasta = a.getFechaHasta();
            return dto;
        }
    }

    public static class CocheraOficinaDTO {
        private Integer codigo;
        private String nombre;
        private String direccion;
        private String descripcion;
        private Double latitud;
        private Double longitud;
        private int cupoMensualistas;
        private LocalDate fechaBaja;
        private boolean activa;

        public static CocheraOficinaDTO fromEntity(Cochera c) {
            if (c == null) return null;
            CocheraOficinaDTO dto = new CocheraOficinaDTO();
            dto.codigo = c.getCodigo();
            dto.nombre = c.getNombre();
            dto.direccion = c.getDireccion();
            dto.descripcion = c.getDescripcion();
            dto.latitud = c.getLatitud();
            dto.longitud = c.getLongitud();
            dto.cupoMensualistas = c.getCupoMensualistas();
            dto.fechaBaja = c.getFechaBaja();
            dto.activa = c.getFechaBaja() == null;
            return dto;
        }
    }

    public static class LugarOficinaDTO {
        private Integer codigo;
        private String descripcion;
        private int numeroPiso;
        private Integer codigoCochera;
        private String nombreCochera;
        private LocalDate fechaBaja;
        private boolean activo;

        public static LugarOficinaDTO fromEntity(Lugar l) {
            if (l == null) return null;
            LugarOficinaDTO dto = new LugarOficinaDTO();
            dto.codigo = l.getCodigo();
            dto.descripcion = l.getDescripcion();
            dto.numeroPiso = l.getNumeroPiso();
            if (l.getCochera() != null) {
                dto.codigoCochera = l.getCochera().getCodigo();
                dto.nombreCochera = l.getCochera().getNombre();
            }
            dto.fechaBaja = l.getFechaBaja();
            dto.activo = l.getFechaBaja() == null;
            return dto;
        }
    }

    public static class TipoEstadiaDTO {
        private Integer numero;
        private String descripcion;

        public static TipoEstadiaDTO fromEntity(TipoEstadia t) {
            if (t == null) return null;
            TipoEstadiaDTO dto = new TipoEstadiaDTO();
            dto.numero = t.getNumero();
            dto.descripcion = t.getDescripcion();
            return dto;
        }
    }

    public static class TipoVehiculoDTO {
        private Integer numero;
        private String nombre;

        public static TipoVehiculoDTO fromEntity(TipoVehiculo t) {
            if (t == null) return null;
            TipoVehiculoDTO dto = new TipoVehiculoDTO();
            dto.numero = t.getNumero();
            dto.nombre = t.getNombre();
            return dto;
        }
    }

    public static class TipoPlanOficinaDTO {
        private Integer codigo;
        private String nombre;
        private String detalle;
        private int porcentajeDescuento;
        private int diasAnticipacionMax;
        private boolean reembolsoCancelacion24h;
        private boolean incluyeBoxMensual;
        private LocalDate fechaBaja;
        private boolean activo;

        public static TipoPlanOficinaDTO fromEntity(TipoPlan p) {
            if (p == null) return null;
            TipoPlanOficinaDTO dto = new TipoPlanOficinaDTO();
            dto.codigo = p.getCodigo();
            dto.nombre = p.getNombre();
            dto.detalle = p.getDetalle();
            dto.porcentajeDescuento = p.getPorcentajeDescuento() != null ? p.getPorcentajeDescuento() : 0;
            dto.diasAnticipacionMax = p.getDiasAnticipacionMax() != null ? p.getDiasAnticipacionMax() : 7;
            dto.reembolsoCancelacion24h = Boolean.TRUE.equals(p.getReembolsoCancelacion24h());
            dto.incluyeBoxMensual = p.isIncluyeBoxMensual();
            dto.fechaBaja = p.getFechaBaja();
            dto.activo = p.getFechaBaja() == null;
            return dto;
        }
    }

    public static class BeneficioDTO {
        private Integer codigoPlan;
        private String nombrePlan;
        private int numero;
        private String descripcion;
        private LocalDateTime fechaCreacion;
        private LocalDateTime fechaBaja;
        private boolean activo;

        public static BeneficioDTO fromEntity(Beneficio b) {
            if (b == null) return null;
            BeneficioDTO dto = new BeneficioDTO();
            dto.codigoPlan = b.getId() != null ? b.getId().getCodigoPlan() : null;
            if (b.getTipoPlan() != null) {
                dto.codigoPlan = b.getTipoPlan().getCodigo();
                dto.nombrePlan = b.getTipoPlan().getNombre();
            }
            dto.numero = b.getNumero();
            dto.descripcion = b.getDescripcion();
            dto.fechaCreacion = b.getFechaCreacion();
            dto.fechaBaja = b.getFechaBaja();
            dto.activo = b.getFechaBaja() == null;
            return dto;
        }
    }

    public static class PrecioPlanDTO {
        private Integer codigoPlan;
        private String nombrePlan;
        private LocalDateTime fechaDesde;
        private BigDecimal precio;

        public static PrecioPlanDTO fromEntity(PrecioHistoricoTP p) {
            if (p == null) return null;
            PrecioPlanDTO dto = new PrecioPlanDTO();
            dto.codigoPlan = p.getId() != null ? p.getId().getCodigoPlan() : null;
            if (p.getTipoPlan() != null) {
                dto.codigoPlan = p.getTipoPlan().getCodigo();
                dto.nombrePlan = p.getTipoPlan().getNombre();
            }
            dto.fechaDesde = p.getFechaDesde();
            dto.precio = p.getPrecio();
            return dto;
        }
    }

    public static class PrecioVehiculoDTO {
        private Integer numeroTipoVehiculo;
        private String nombreTipoVehiculo;
        private LocalDateTime fechaDesde;
        private BigDecimal precio;

        public static PrecioVehiculoDTO fromEntity(PrecioHistoricoTV p) {
            if (p == null) return null;
            PrecioVehiculoDTO dto = new PrecioVehiculoDTO();
            dto.numeroTipoVehiculo = p.getId() != null ? p.getId().getNumeroTipoVehiculo() : null;
            if (p.getTipoVehiculo() != null) {
                dto.numeroTipoVehiculo = p.getTipoVehiculo().getNumero();
                dto.nombreTipoVehiculo = p.getTipoVehiculo().getNombre();
            }
            dto.fechaDesde = p.getFechaDesde();
            dto.precio = p.getPrecio();
            return dto;
        }
    }

    public static class SuscripcionOficinaDTO {
        private Integer numeroUsuario;
        private String nombreCompletoUsuario;
        private String mailUsuario;
        private Integer codigoPlan;
        private String nombrePlan;
        private boolean incluyeBoxMensual;
        private LocalDateTime fechaDesde;
        private LocalDateTime fechaHasta;
        private String estado;
        private String planSiguiente;
        private Integer codigoCocheraFija;
        private String nombreCocheraFija;
        private Integer codigoLugarFijo;

        public static SuscripcionOficinaDTO fromEntity(Suscripcion s) {
            if (s == null) return null;
            SuscripcionOficinaDTO dto = new SuscripcionOficinaDTO();
            if (s.getUsuario() != null) {
                dto.numeroUsuario = s.getUsuario().getNumero();
                dto.nombreCompletoUsuario = s.getUsuario().getNombre() + " " + s.getUsuario().getApellido();
                dto.mailUsuario = s.getUsuario().getMail();
            } else if (s.getId() != null) {
                dto.numeroUsuario = s.getId().getNumero();
            }
            if (s.getTipoPlan() != null) {
                dto.codigoPlan = s.getTipoPlan().getCodigo();
                dto.nombrePlan = s.getTipoPlan().getNombre();
                dto.incluyeBoxMensual = s.getTipoPlan().isIncluyeBoxMensual();
            } else if (s.getId() != null) {
                dto.codigoPlan = s.getId().getCodigo();
            }
            dto.fechaDesde = s.getId() != null ? s.getId().getFechaDesde() : null;
            dto.fechaHasta = s.getFechaHasta();
            dto.estado = s.getEstado() != null ? s.getEstado().name() : null;
            dto.planSiguiente = s.getTipoPlanSiguiente() != null ? s.getTipoPlanSiguiente().getNombre() : null;
            if (s.getCocheraFija() != null) {
                dto.codigoCocheraFija = s.getCocheraFija().getCodigo();
                dto.nombreCocheraFija = s.getCocheraFija().getNombre();
            }
            if (s.getLugarFijo() != null) {
                dto.codigoLugarFijo = s.getLugarFijo().getCodigo();
            }
            return dto;
        }
    }

    public static class PagoSuscripcionOficinaDTO {
        private Integer id;
        private Integer numeroUsuario;
        private String nombreCompletoUsuario;
        private Integer codigoPlan;
        private String nombrePlan;
        private LocalDateTime fechaHoraEmision;
        private LocalDateTime fechaHoraPago;
        private BigDecimal monto;
        private String tipoPago;
        private String estado;
        private String idTransaccionMp;

        public static PagoSuscripcionOficinaDTO fromEntity(PagoSuscripcion p) {
            if (p == null) return null;
            PagoSuscripcionOficinaDTO dto = new PagoSuscripcionOficinaDTO();
            dto.id = p.getId();
            if (p.getSuscripcion() != null) {
                Suscripcion s = p.getSuscripcion();
                if (s.getUsuario() != null) {
                    dto.numeroUsuario = s.getUsuario().getNumero();
                    dto.nombreCompletoUsuario = s.getUsuario().getNombre() + " " + s.getUsuario().getApellido();
                } else if (s.getId() != null) {
                    dto.numeroUsuario = s.getId().getNumero();
                }
                if (s.getTipoPlan() != null) {
                    dto.codigoPlan = s.getTipoPlan().getCodigo();
                    dto.nombrePlan = s.getTipoPlan().getNombre();
                } else if (s.getId() != null) {
                    dto.codigoPlan = s.getId().getCodigo();
                }
            }
            dto.fechaHoraEmision = p.getFechaHoraEmision();
            dto.fechaHoraPago = p.getFechaHoraPago();
            dto.monto = p.getMonto();
            dto.tipoPago = p.getTipoPago() != null ? p.getTipoPago().name() : null;
            dto.estado = p.getEstado() != null ? p.getEstado().name() : null;
            dto.idTransaccionMp = p.getIdTransaccionMp();
            return dto;
        }
    }
}
