package com.lamesa.security;

/** Selecciona una entrada autorizada; no concede permisos ni sustituye las guardias de las rutas. */
public final class DestinoPortal {
    private DestinoPortal() { }

    public static String para(UsuarioAutenticado usuario) {
        var permisos = usuario.getAuthorities().stream().map(a -> a.getAuthority()).toList();
        String rol = usuario.rol();
        if ("CLIENTE".equals(rol) && permisos.contains("GESTIONAR_RESERVAS_PROPIAS")) return "/cliente";
        if ("ADMINISTRADOR".equals(rol) && permisos.contains("GESTIONAR_USUARIOS_ROLES")) return "/admin";
        boolean personal = "ADMINISTRADOR".equals(rol) || "RECEPCIONISTA".equals(rol);
        if (personal && permisos.contains("VER_PANEL_RESERVAS")) return "/recepcion";
        if (personal && permisos.contains("GESTIONAR_MESAS")) return "/recepcion/mesas";
        if (personal && permisos.contains("BUSCAR_CLIENTES")) return "/recepcion/clientes";
        if ((personal || "CLIENTE".equals(rol)) && permisos.contains("CONSULTAR_DISPONIBILIDAD")) return "/disponibilidad";
        if (permisos.contains("EDITAR_PERFIL_PROPIO")) return "/mi-perfil";
        return "/panel";
    }
}
