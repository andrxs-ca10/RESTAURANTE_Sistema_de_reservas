package com.lamesa.service;

import java.sql.SQLException;
import java.util.function.Supplier;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service @Profile("mysql")
public class AuditService {
    private final JdbcTemplate jdbc;private final TransactionTemplate transacciones;
    public AuditService(JdbcTemplate jdbc,org.springframework.transaction.PlatformTransactionManager manager) {
        this.jdbc=jdbc;this.transacciones=new TransactionTemplate(manager);
    }
    public <T> T comoResponsable(Supplier<T> operacion) {
        long actor=AuthService.identidad();
        return transacciones.execute(status -> jdbc.execute((ConnectionCallback<T>) connection -> {
            try(var p=connection.prepareStatement("SET @usuario_actual=?")){p.setLong(1,actor);p.execute();}
            try {return operacion.get();}
            finally {
                try(var p=connection.prepareStatement("SET @usuario_actual=NULL")){p.execute();}
                catch(SQLException e){connection.abort(Runnable::run);throw e;}
            }
        }));
    }
}
