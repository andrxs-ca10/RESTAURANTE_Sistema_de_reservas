package com.lamesa;

import com.lamesa.dto.RegistroForm;
import com.lamesa.exception.DatoDuplicadoException;
import com.lamesa.repository.UsuarioRepository;
import com.lamesa.security.UsuarioAutenticado;
import com.lamesa.service.*;
import java.nio.file.*;
import java.time.Clock;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest @ActiveProfiles({"mysql","dev"})
@EnabledIfEnvironmentVariable(named="LA_MESA_DB_RULES",matches="true")
class IamMysqlTest {
    @Autowired WebApplicationContext contexto;
    @Autowired JdbcTemplate jdbc;
    @Autowired AuthService auth;
    @Autowired UsuarioRepository usuarios;
    @Autowired RecuperacionService recuperacion;
    @Autowired PermisosService permisos;
    @Autowired AuditService auditoria;
    @Autowired BCryptPasswordEncoder encoder;
    @Autowired Clock reloj;
    MockMvc mvc;
    static final AtomicLong contador=new AtomicLong(System.currentTimeMillis());
    String clave(){return System.getenv("DEMO_CLIENTE_PASSWORD");}
    @BeforeEach void preparar(){assertThat(System.getenv("DB_URL")).contains(":3326/");mvc=MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity()).build();}
    RegistroForm formulario(){var f=new RegistroForm();f.setNombre("Cliente Integración");f.setCorreo("it-"+UUID.randomUUID()+"@test.test");f.setTelefono(Long.toString(contador.incrementAndGet()));f.setContrasena(clave());f.setConfirmacion(clave());return f;}
    RegistroForm cliente(){var f=formulario();auth.registrar(f);return f;}
    MockHttpSession login(String correo,String clave,String destino) throws Exception {
        return (MockHttpSession)mvc.perform(post("/login").with(csrf()).param("username",correo).param("password",clave))
            .andExpect(status().isFound()).andExpect(redirectedUrl(destino)).andReturn().getRequest().getSession(false);
    }
    void comoAdmin(Runnable operacion){
        var u=new UsuarioAutenticado(usuarios.porCorreo("admin@restaurante.test").orElseThrow(),reloj);
        var ctx=SecurityContextHolder.createEmptyContext();ctx.setAuthentication(new UsernamePasswordAuthenticationToken(u,null,u.getAuthorities()));
        SecurityContextHolder.setContext(ctx);try{operacion.run();}finally{SecurityContextHolder.clearContext();}
    }
    String codigo(String id) throws Exception {
        Path archivo=Path.of(".local-mail",id+".eml");long limite=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(8);
        while(System.nanoTime()<limite){
            if(Files.exists(archivo)){
                var match=java.util.regex.Pattern.compile("Código: ([0-9]{6})").matcher(Files.readString(archivo));
                if(match.find())return match.group(1);
            }
            Thread.sleep(50);
        }
        throw new AssertionError("No llegó el correo local completo dentro del plazo");
    }

    @Test @Transactional void loginEligeUnModuloPermitidoCuandoElClienteNoTieneAccesoAlPortalDeReservas() throws Exception {
        var f=cliente();
        int rol=jdbc.queryForObject("SELECT id_rol FROM roles WHERE nombre='CLIENTE'",Integer.class);
        var seleccion=jdbc.queryForList("SELECT rp.id_permiso FROM roles_permisos rp JOIN permisos p ON p.id_permiso=rp.id_permiso WHERE rp.id_rol=? AND p.nombre<>'GESTIONAR_RESERVAS_PROPIAS'",Integer.class,rol);
        comoAdmin(()->permisos.cambiarPermisos(rol,seleccion));
        var sesion=login(f.getCorreo(),clave(),"/disponibilidad");
        mvc.perform(get("/disponibilidad").session(sesion)).andExpect(status().isOk());
        mvc.perform(get("/cliente").session(sesion)).andExpect(status().isForbidden());
    }

    @Test @Transactional void registroAsignaSoloClienteYHashReal() throws Exception {
        var f=formulario();mvc.perform(post("/registro").with(csrf()).param("nombre",f.getNombre()).param("correo",f.getCorreo()).param("telefono",f.getTelefono()).param("contrasena",clave()).param("confirmacion",clave()).param("rol","ADMINISTRADOR").param("estado","INACTIVO"))
            .andExpect(status().isFound()).andExpect(redirectedUrl("/login?registro"));
        var c=usuarios.porCorreo(f.getCorreo()).orElseThrow();assertThat(c.rol()).isEqualTo("CLIENTE");assertThat(c.activa()).isTrue();assertThat(encoder.matches(clave(),c.hash())).isTrue();
    }
    @Test @Transactional void camposInvalidosClaveDebilYConfirmacionNoCoincidente() throws Exception {
        var pagina=mvc.perform(post("/registro").with(csrf()).param("nombre","").param("correo","invalido").param("telefono","123").param("contrasena","debil").param("confirmacion","otra"))
            .andExpect(status().isOk()).andExpect(model().attributeHasFieldErrors("form","nombre","correo","telefono","claveValida","coinciden")).andReturn();
        var nueva=mvc.perform(post("/recuperar/nueva").with(csrf()).param("contrasena","debil").param("confirmacion","otra"))
            .andExpect(status().isOk()).andExpect(model().attributeHasFieldErrors("form","claveValida","coinciden")).andReturn();
        for(var resultado:List.of(pagina,nueva)) {
            String html=resultado.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
            assertThat(html).containsPattern("<input[^>]*id=\"contrasena\"[^>]*aria-invalid=\"true\"")
                .containsPattern("<input[^>]*id=\"confirmacion\"[^>]*aria-invalid=\"true\"")
                .contains("id=\"error-clave\"", "id=\"error-confirmacion\"");
        }
    }
    @Test @Transactional void duplicadosEnBd() {
        var primero=cliente();var correo=formulario();correo.setCorreo(primero.getCorreo());
        assertThatThrownBy(()->auth.registrar(correo)).isInstanceOf(DatoDuplicadoException.class);
        var tel=formulario();tel.setTelefono(primero.getTelefono());assertThatThrownBy(()->auth.registrar(tel)).isInstanceOf(DatoDuplicadoException.class);
    }
    @ParameterizedTest @CsvSource({"admin@restaurante.test,DEMO_ADMIN_PASSWORD,/admin","recepcion@restaurante.test,DEMO_RECEPCION_PASSWORD,/recepcion","ana.torres@correo.test,DEMO_CLIENTE_PASSWORD,/cliente"})
    void loginRedirigeSegunRol(String email,String variable,String destino) throws Exception {
        var sesion=login(email,System.getenv(variable),destino);mvc.perform(get(destino).session(sesion)).andExpect(status().isOk());
    }
    @Test @Transactional void fallosBloqueoYDesbloqueoTemporal() throws Exception {
        var f=cliente();for(int i=0;i<5;i++)login(f.getCorreo(),UUID.randomUUID().toString(),"/login?error");
        assertThat(usuarios.porCorreo(f.getCorreo()).orElseThrow().bloqueada(reloj)).isTrue();
        login(f.getCorreo(),clave(),"/login?error");
        jdbc.update("UPDATE usuarios SET bloqueado_hasta=NOW()-INTERVAL 1 MINUTE WHERE correo=?",f.getCorreo());
        login(f.getCorreo(),UUID.randomUUID().toString(),"/login?error");
        assertThat(jdbc.queryForObject("SELECT intentos_fallidos FROM usuarios WHERE correo=?",Integer.class,f.getCorreo())).isEqualTo(1);
        login(f.getCorreo(),clave(),"/cliente");assertThat(jdbc.queryForObject("SELECT intentos_fallidos FROM usuarios WHERE correo=?",Integer.class,f.getCorreo())).isZero();
    }
    @Test @Transactional void cuentaInactivaNoAutentica() throws Exception {
        var f=cliente();jdbc.update("UPDATE usuarios SET estado='INACTIVO' WHERE correo=?",f.getCorreo());login(f.getCorreo(),clave(),"/login?error");
    }
    @Test @Transactional void rutasCsrfLogoutYEscalamiento() throws Exception {
        mvc.perform(get("/cliente")).andExpect(status().isFound());
        mvc.perform(post("/registro")).andExpect(status().isForbidden());
        var f=cliente();var sesion=login(f.getCorreo(),clave(),"/cliente");
        mvc.perform(get("/admin").session(sesion)).andExpect(status().isForbidden());
        mvc.perform(post("/admin/usuarios/1").session(sesion).with(csrf()).param("rol","1").param("estado","INACTIVO")).andExpect(status().isForbidden());
        mvc.perform(post("/logout").session(sesion)).andExpect(status().isForbidden());
        mvc.perform(get("/cliente").session(sesion)).andExpect(status().isOk());
        mvc.perform(post("/logout").session(sesion).with(csrf())).andExpect(redirectedUrl("/?salida"));assertThat(sesion.isInvalid()).isTrue();
    }
    @Test void reservaPropiaYReservaAjena() throws Exception {
        var sesion=login("ana.torres@correo.test",clave(),"/cliente");
        long ana=usuarios.porCorreo("ana.torres@correo.test").orElseThrow().id();
        Long propia=jdbc.queryForObject("SELECT MIN(id_reserva) FROM reservas WHERE id_cliente=?",Long.class,ana);
        Long ajena=jdbc.queryForObject("SELECT MIN(id_reserva) FROM reservas WHERE id_cliente<>?",Long.class,ana);
        mvc.perform(get("/cliente/reservas/"+propia).session(sesion)).andExpect(status().isOk());
        mvc.perform(get("/cliente/reservas/"+ajena).session(sesion)).andExpect(status().isNotFound());
    }
    @Test @Transactional void cambioDinamicoDePermisosInvalidaSesion() throws Exception {
        var f=cliente();var sesion=login(f.getCorreo(),clave(),"/cliente");
        int rol=jdbc.queryForObject("SELECT id_rol FROM roles WHERE nombre='CLIENTE'",Integer.class);
        var seleccion=jdbc.queryForList("SELECT rp.id_permiso FROM roles_permisos rp JOIN permisos p ON p.id_permiso=rp.id_permiso WHERE rp.id_rol=? AND p.nombre<>'EDITAR_PERFIL_PROPIO'",Integer.class,rol);
        comoAdmin(()->permisos.cambiarPermisos(rol,seleccion));
        mvc.perform(get("/mi-perfil").session(sesion)).andExpect(status().isFound());
        var nueva=login(f.getCorreo(),clave(),"/cliente");mvc.perform(get("/mi-perfil").session(nueva)).andExpect(status().isForbidden());
        assertThat(jdbc.queryForObject("SELECT @usuario_actual",String.class)).isNull();
    }
    @Test @Transactional void cambioExternoDeEstadoInvalidaSesion() throws Exception {
        var f=cliente();var sesion=login(f.getCorreo(),clave(),"/cliente");jdbc.update("UPDATE usuarios SET estado='INACTIVO' WHERE correo=?",f.getCorreo());
        mvc.perform(get("/cliente").session(sesion)).andExpect(status().isFound()).andExpect(redirectedUrl("/login?actualizada"));
    }
    @Test @Transactional void perfilUsaIdentidadDeSesion() throws Exception {
        var f=cliente();var otra=cliente();var sesion=login(f.getCorreo(),clave(),"/cliente");
        mvc.perform(post("/mi-perfil").session(sesion).with(csrf()).param("id_usuario",Long.toString(usuarios.porCorreo(otra.getCorreo()).orElseThrow().id())).param("nombre","Nombre Actualizado").param("correo",f.getCorreo()).param("telefono",f.getTelefono()))
            .andExpect(status().isFound());
        assertThat(usuarios.porCorreo(f.getCorreo()).orElseThrow().nombre()).isEqualTo("Nombre Actualizado");assertThat(usuarios.porCorreo(otra.getCorreo()).orElseThrow().nombre()).isEqualTo(otra.getNombre());
    }
    @Test void recuperacionValidaUsoUnicoYSesiones() throws Exception {
        var f=cliente();var sesion=login(f.getCorreo(),clave(),"/cliente");String id=recuperacion.solicitar(f.getCorreo(),"test-"+UUID.randomUUID());
        assertThat(((byte[])jdbc.queryForMap("SELECT codigo_hmac FROM recuperaciones_acceso WHERE id=?",id).get("codigo_hmac")).length).isEqualTo(32);
        String code=codigo(id);var concesion=recuperacion.verificar(id,code).orElseThrow();assertThat(recuperacion.verificar(id,code)).isEmpty();
        String nueva="Zz9!"+UUID.randomUUID().toString().replace("-","");
        assertThat(recuperacion.completar(id,concesion,nueva,nueva)).isTrue();assertThat(recuperacion.completar(id,concesion,nueva,nueva)).isFalse();
        assertThat(encoder.matches(nueva,usuarios.porCorreo(f.getCorreo()).orElseThrow().hash())).isTrue();mvc.perform(get("/cliente").session(sesion)).andExpect(status().isFound());
    }
    @Test void codigoIncorrectoIntentosYVencimiento() throws Exception {
        var f=cliente();String id=recuperacion.solicitar(f.getCorreo(),"test-"+UUID.randomUUID());String code=codigo(id);
        String incorrecto=code.equals("000000")?"999999":"000000";
        for(int i=0;i<5;i++)assertThat(recuperacion.verificar(id,incorrecto)).isEmpty();assertThat(recuperacion.verificar(id,code)).isEmpty();
        var otro=cliente();String vencido=recuperacion.solicitar(otro.getCorreo(),"test-"+UUID.randomUUID());String previo=codigo(vencido);
        jdbc.update("UPDATE recuperaciones_acceso SET creado=NOW()-INTERVAL 20 MINUTE,valido_hasta=NOW()-INTERVAL 1 MINUTE WHERE id=?",vencido);
        assertThat(recuperacion.verificar(vencido,previo)).isEmpty();
    }
    @Test void limitesDeSolicitudRespuestaNeutralEInvalidacionAnterior() throws Exception {
        var f=cliente();String origen="test-"+UUID.randomUUID();String id=recuperacion.solicitar(f.getCorreo(),origen);String code=codigo(id);
        String limitado=recuperacion.solicitar(f.getCorreo(),origen);assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM recuperaciones_acceso WHERE id=?",Integer.class,limitado)).isZero();
        jdbc.update("UPDATE recuperaciones_acceso SET creado=creado-INTERVAL 61 SECOND WHERE id=?",id);
        String nuevo=recuperacion.solicitar(f.getCorreo(),origen);codigo(nuevo);assertThat(recuperacion.verificar(id,code)).isEmpty();
        for(int i=0;i<3;i++){jdbc.update("UPDATE recuperaciones_acceso SET creado=creado-INTERVAL 61 SECOND WHERE id_usuario=?",usuarios.porCorreo(f.getCorreo()).orElseThrow().id());recuperacion.solicitar(f.getCorreo(),origen);}
        jdbc.update("UPDATE recuperaciones_acceso SET creado=creado-INTERVAL 61 SECOND WHERE id_usuario=?",usuarios.porCorreo(f.getCorreo()).orElseThrow().id());
        String sexta=recuperacion.solicitar(f.getCorreo(),origen);assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM recuperaciones_acceso WHERE id=?",Integer.class,sexta)).isZero();
        String inexistente=recuperacion.solicitar(UUID.randomUUID()+"@test.test","test-"+UUID.randomUUID());assertThat(inexistente).hasSize(36);assertThat(Files.exists(Path.of(".local-mail",inexistente+".eml"))).isFalse();
    }
    @Test @Transactional void auditoriaRolEstadoYLimpiezaTrasExcepcion() {
        var f=cliente();long id=usuarios.porCorreo(f.getCorreo()).orElseThrow().id();int rol=jdbc.queryForObject("SELECT id_rol FROM roles WHERE nombre='RECEPCIONISTA'",Integer.class);
        comoAdmin(()->permisos.cambiarCuenta(id,rol,"INACTIVO"));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM registros_cambio WHERE id_usuario_afectado=?",Integer.class,id)).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT @usuario_actual",String.class)).isNull();
        comoAdmin(()->assertThatThrownBy(()->auditoria.comoResponsable(()->{throw new IllegalStateException("prueba de rollback");})).isInstanceOf(IllegalStateException.class));
        assertThat(jdbc.queryForObject("SELECT @usuario_actual",String.class)).isNull();
    }
    @Test void vistasPublicasYErroresNoExponenDatos() throws Exception {
        for(String ruta:List.of("/","/login","/registro","/recuperar"))mvc.perform(get(ruta)).andExpect(status().isOk());
        for(String fuente:List.of("inter","space-grotesk")) {
            var recurso=mvc.perform(get("/fonts/"+fuente+"-latin-wght-normal.woff2"))
                .andExpect(status().isOk()).andReturn();
            assertThat(recurso.getResponse().getContentAsByteArray()).startsWith(new byte[]{'w','O','F','2'});
        }
        var sesion=login("admin@restaurante.test",System.getenv("DEMO_ADMIN_PASSWORD"),"/admin");
        for(String ruta:List.of("/admin/usuarios","/admin/permisos","/admin/auditoria","/mi-perfil"))mvc.perform(get(ruta).session(sesion)).andExpect(status().isOk());
        mvc.perform(get("/pagina-que-no-existe").session(sesion)).andExpect(status().isNotFound());
    }

    @Test void registroConcurrenteNoDuplicaCorreo() throws Exception {
        var uno=formulario();var dos=formulario();dos.setCorreo(uno.getCorreo());
        var inicio=new java.util.concurrent.CountDownLatch(1);
        try(var pool=java.util.concurrent.Executors.newFixedThreadPool(2)) {
            var tareas=List.of(uno,dos).stream().map(f -> pool.submit(()->{
                inicio.await();try{auth.registrar(f);return true;}catch(DatoDuplicadoException e){return false;}
            })).toList();inicio.countDown();
            assertThat(List.of(tareas.get(0).get(15,java.util.concurrent.TimeUnit.SECONDS),tareas.get(1).get(15,java.util.concurrent.TimeUnit.SECONDS))).containsExactlyInAnyOrder(true,false);
        }
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM usuarios WHERE correo=?",Integer.class,uno.getCorreo())).isEqualTo(1);
    }

    @Test void limitaSolicitudesPorOrigenSinEnumerar() {
        String origen="test-"+UUID.randomUUID();String primero=null;
        for(int i=0;i<20;i++){String id=recuperacion.solicitar(UUID.randomUUID()+"@test.test",origen);if(i==0)primero=id;}
        String ultimo=recuperacion.solicitar(UUID.randomUUID()+"@test.test",origen);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM recuperaciones_acceso WHERE id=?",Integer.class,ultimo)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM recuperaciones_acceso WHERE origen_hmac=(SELECT origen_hmac FROM recuperaciones_acceso WHERE id=?)",Integer.class,primero)).isEqualTo(20);
    }

    @Test void variantesDeCorreoSegunCollationCompartenLimite() {
        var f=cliente();String origen="test-"+UUID.randomUUID();
        String primero=recuperacion.solicitar(f.getCorreo().replace("it-","ít-"),origen);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM recuperaciones_acceso WHERE id=?",Integer.class,primero)).isEqualTo(1);
        String segundo=recuperacion.solicitar(f.getCorreo(),origen);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM recuperaciones_acceso WHERE id=?",Integer.class,segundo)).isZero();
    }

    @Test void pagina403AdmiteForwardDePost() throws Exception {
        var sesion=login("admin@restaurante.test",System.getenv("DEMO_ADMIN_PASSWORD"),"/admin");
        mvc.perform(post("/error/403").with(csrf()).session(sesion)).andExpect(status().isForbidden());
    }

    @Test @Transactional void perfilRechazaDuplicadosYTelefonoSinDigitos() throws Exception {
        var f=cliente();var otra=cliente();var sesion=login(f.getCorreo(),clave(),"/cliente");
        mvc.perform(post("/mi-perfil").session(sesion).with(csrf()).param("nombre",f.getNombre()).param("correo",otra.getCorreo()).param("telefono",f.getTelefono()))
            .andExpect(status().isOk()).andExpect(model().attributeHasFieldErrors("form","correo"));
        mvc.perform(post("/mi-perfil").session(sesion).with(csrf()).param("nombre",f.getNombre()).param("correo",f.getCorreo()).param("telefono",otra.getTelefono()))
            .andExpect(status().isOk()).andExpect(model().attributeHasFieldErrors("form","telefono"));
        mvc.perform(post("/registro").with(csrf()).param("nombre",f.getNombre()).param("correo",f.getCorreo()).param("telefono","-------").param("contrasena",clave()).param("confirmacion",clave()))
            .andExpect(status().isOk()).andExpect(model().attributeHasFieldErrors("form","telefono"));
        assertThat(usuarios.porCorreo(f.getCorreo()).orElseThrow().telefono()).isEqualTo(f.getTelefono());
    }
}
