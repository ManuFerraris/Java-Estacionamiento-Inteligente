import { useRef } from 'react';
import { QRCodeCanvas } from 'qrcode.react';

/**
 * Modal reutilizable para mostrar y descargar en PNG un Pase QR firmado digitalmente
 * (Reserva eventual o Mensualista). Utiliza <QRCodeCanvas /> sin dangerouslySetInnerHTML.
 */
export default function QrPassModal({
  abierto,
  onClose,
  titulo = 'Pase de Acceso QR',
  subtitulo = '',
  codigoQr = '',
  nombreArchivo = 'Pase-QR.png',
  colorHeader = 'bg-primary',
}) {
  const canvasWrapperRef = useRef(null);

  if (!abierto || !codigoQr) {
    return null;
  }

  const handleDescargarPng = () => {
    const canvas = canvasWrapperRef.current?.querySelector('canvas');
    if (!canvas) return;

    const enlace = document.createElement('a');
    enlace.href = canvas.toDataURL('image/png');
    enlace.download = nombreArchivo;
    enlace.click();
  };

  return (
    <>
      <div className="modal-backdrop fade show" onClick={onClose} />
      <div
        className="modal fade show d-block"
        tabIndex="-1"
        role="dialog"
        aria-modal="true"
        aria-label={titulo}
        onClick={onClose}
      >
        <div
          className="modal-dialog modal-dialog-centered"
          onClick={(e) => e.stopPropagation()}
        >
          <div className="modal-content border-0 rounded-4 shadow-lg overflow-hidden">
            <div className={`modal-header ${colorHeader} text-white border-0`}>
              <h5 className="modal-title fw-bold">
                <i className="bi bi-qr-code-scan me-2" />
                {titulo}
              </h5>
              <button
                type="button"
                className="btn-close btn-close-white"
                aria-label="Cerrar"
                onClick={onClose}
              />
            </div>

            <div className="modal-body p-4 text-center">
              {subtitulo && <p className="small text-muted mb-3">{subtitulo}</p>}

              <div
                ref={canvasWrapperRef}
                className="p-3 bg-white rounded-4 d-inline-block border shadow-sm mb-3"
              >
                <QRCodeCanvas
                  value={codigoQr}
                  size={230}
                  level="M"
                  includeMargin
                  bgColor="#ffffff"
                  fgColor="#0f172a"
                />
              </div>

              <div className="small text-muted mb-3">
                <i className="bi bi-shield-check text-success me-1" />
                Pase oficial con firma criptográfica HMAC-SHA256. Presentalo en la barrera al
                ingresar y al salir.
              </div>

              <div className="d-flex justify-content-center gap-2">
                <button
                  type="button"
                  className="btn btn-primary fw-semibold px-4"
                  onClick={handleDescargarPng}
                >
                  <i className="bi bi-download me-2" />
                  Descargar PNG
                </button>
                <button
                  type="button"
                  className="btn btn-outline-secondary fw-semibold"
                  onClick={onClose}
                >
                  Cerrar
                </button>
              </div>
            </div>
          </div>
        </div>
      </div>
    </>
  );
}
