package estacionamiento.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import estacionamiento.domain.Cochera;
import estacionamiento.repository.CocheraTipoEstadiaRepository;
import estacionamiento.repository.LugarRepository;
import estacionamiento.repository.TipoEstadiaRepository;
import estacionamiento.repository.memoria.CocheraRepositoryMemoria;

class CocheraServiceTest {

    private CocheraRepositoryMemoria cocheraRepository;
    private CocheraService cocheraService;

    @BeforeEach
    void setUp() {
        cocheraRepository = new CocheraRepositoryMemoria();
        cocheraService = new CocheraService(
            cocheraRepository,
            mock(CocheraTipoEstadiaRepository.class),
            mock(LugarRepository.class),
            mock(TipoEstadiaRepository.class)
        );
    }

    private Cochera crearCocheraBase(Integer codigo) {
        return new Cochera(codigo, "Cochera Centro", "Sarmiento 1553", "Cubierta 24hs");
    }

    @Test
    void guardar_conCoordenadasValidas_persisteLatitudYLongitud() {
        Cochera c = crearCocheraBase(1);
        c.setLatitud(-32.95485);
        c.setLongitud(-60.63671);

        cocheraService.guardar(c);

        Cochera guardada = cocheraService.buscarPorCodigo(1);
        assertEquals(-32.95485, guardada.getLatitud());
        assertEquals(-60.63671, guardada.getLongitud());
    }

    @Test
    void guardar_sinCoordenadas_permiteCamposNullOpcionales() {
        Cochera c = crearCocheraBase(2);

        cocheraService.guardar(c);

        Cochera guardada = cocheraService.buscarPorCodigo(2);
        assertNull(guardada.getLatitud());
        assertNull(guardada.getLongitud());
    }

    @Test
    void guardar_conSoloUnaCoordenada_lanzaIllegalArgumentException() {
        Cochera soloLat = crearCocheraBase(3);
        soloLat.setLatitud(-32.9468);
        assertThrows(IllegalArgumentException.class, () -> cocheraService.guardar(soloLat));

        Cochera soloLng = crearCocheraBase(4);
        soloLng.setLongitud(-60.6393);
        assertThrows(IllegalArgumentException.class, () -> cocheraService.guardar(soloLng));
    }

    @Test
    void guardar_conLatitudFueraDeRango_lanzaIllegalArgumentException() {
        Cochera latAlta = crearCocheraBase(5);
        latAlta.setLatitud(90.0001);
        latAlta.setLongitud(-60.6393);
        assertThrows(IllegalArgumentException.class, () -> cocheraService.guardar(latAlta));

        Cochera latBaja = crearCocheraBase(6);
        latBaja.setLatitud(-91.0);
        latBaja.setLongitud(-60.6393);
        assertThrows(IllegalArgumentException.class, () -> cocheraService.guardar(latBaja));
    }

    @Test
    void guardar_conLongitudFueraDeRango_lanzaIllegalArgumentException() {
        Cochera lngAlta = crearCocheraBase(7);
        lngAlta.setLatitud(-32.9468);
        lngAlta.setLongitud(180.5);
        assertThrows(IllegalArgumentException.class, () -> cocheraService.guardar(lngAlta));

        Cochera lngBaja = crearCocheraBase(8);
        lngBaja.setLatitud(-32.9468);
        lngBaja.setLongitud(-181.0);
        assertThrows(IllegalArgumentException.class, () -> cocheraService.guardar(lngBaja));
    }

    @Test
    void guardar_conCoordenadasNaNOInfinito_lanzaIllegalArgumentException() {
        Cochera nan = crearCocheraBase(9);
        nan.setLatitud(Double.NaN);
        nan.setLongitud(-60.6393);
        assertThrows(IllegalArgumentException.class, () -> cocheraService.guardar(nan));

        Cochera inf = crearCocheraBase(10);
        inf.setLatitud(-32.9468);
        inf.setLongitud(Double.POSITIVE_INFINITY);
        assertThrows(IllegalArgumentException.class, () -> cocheraService.guardar(inf));
    }

    @Test
    void actualizar_actualizaYPermiteLimpiarCoordenadasANull() {
        Cochera original = crearCocheraBase(11);
        original.setLatitud(-32.9468);
        original.setLongitud(-60.6393);
        cocheraService.guardar(original);

        Cochera editada = crearCocheraBase(11);
        editada.setDireccion("Mitre 800");
        editada.setLatitud(-32.94674);
        editada.setLongitud(-60.64010);
        cocheraService.actualizar(11, editada);

        Cochera actualizada = cocheraService.buscarPorCodigo(11);
        assertEquals(-32.94674, actualizada.getLatitud());
        assertEquals(-60.64010, actualizada.getLongitud());

        Cochera sinGps = crearCocheraBase(11);
        sinGps.setLatitud(null);
        sinGps.setLongitud(null);
        cocheraService.actualizar(11, sinGps);

        Cochera limpiada = cocheraService.buscarPorCodigo(11);
        assertNull(limpiada.getLatitud());
        assertNull(limpiada.getLongitud());
    }
}
