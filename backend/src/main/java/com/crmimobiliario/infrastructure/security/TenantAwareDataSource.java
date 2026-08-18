package com.crmimobiliario.infrastructure.security;

import org.springframework.jdbc.datasource.DelegatingDataSource;

import javax.sql.DataSource;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * DataSource que propaga {@link TenantContext} para o Postgres através da
 * variável de sessão `app.tenant_id`, lida pelas políticas de Row-Level
 * Security definidas na migration V2. A variável é (re)aplicada, via um
 * proxy dinâmico sobre a Connection, imediatamente antes do primeiro
 * statement preparado após qualquer mudança de tenant — inclusive no meio de
 * uma mesma transação (necessário no login, que primeiro busca o usuário sem
 * saber o tenant e só depois de autenticado passa a conhecê-lo).
 */
public class TenantAwareDataSource extends DelegatingDataSource {

    private static final Set<String> STATEMENT_METHODS = Set.of("prepareStatement", "createStatement", "prepareCall");

    public TenantAwareDataSource(DataSource targetDataSource) {
        super(targetDataSource);
    }

    @Override
    public Connection getConnection() throws SQLException {
        return wrap(obtainTargetDataSource().getConnection());
    }

    @Override
    public Connection getConnection(String username, String password) throws SQLException {
        return wrap(obtainTargetDataSource().getConnection(username, password));
    }

    private Connection wrap(Connection target) {
        return (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                new TenantConnectionHandler(target));
    }

    private static final class TenantConnectionHandler implements InvocationHandler {

        private static final Object UNSET = new Object();

        private final Connection target;
        private Object lastAppliedTenant = UNSET;

        private TenantConnectionHandler(Connection target) {
            this.target = target;
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            if (STATEMENT_METHODS.contains(method.getName())) {
                applyTenantIfChanged();
            }
            try {
                return method.invoke(target, args);
            } catch (InvocationTargetException e) {
                throw e.getCause();
            }
        }

        private void applyTenantIfChanged() throws SQLException {
            UUID currentTenant = TenantContext.get();
            if (Objects.equals(lastAppliedTenant, currentTenant)) {
                return;
            }
            String value = currentTenant == null ? "" : currentTenant.toString();
            try (PreparedStatement ps = target.prepareStatement("SELECT set_config('app.tenant_id', ?, false)")) {
                ps.setString(1, value);
                ps.execute();
            }
            lastAppliedTenant = currentTenant;
        }
    }
}
