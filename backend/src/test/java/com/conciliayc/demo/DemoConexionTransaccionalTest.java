package com.conciliayc.demo;

import java.sql.Connection;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.ConnectionHolder;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Regression: JdbcTemplate wraps the transaction-bound connection in a proxy. No Oracle. */
class DemoConexionTransaccionalTest {
    @Test void proxyDeJdbcTemplateReconoceConexionVinculada() throws Exception {
        DataSource ds=mock(DataSource.class);
        Connection c=mock(Connection.class);
        when(c.getAutoCommit()).thenReturn(false);
        TransactionSynchronizationManager.bindResource(ds,new ConnectionHolder(c));
        try {
            JdbcTemplate jdbc=new JdbcTemplate(ds);
            jdbc.execute((ConnectionCallback<Void>) proxy -> {
                assertNotSame(c,proxy);
                assertSame(c,DataSourceUtils.getTargetConnection(proxy));
                assertTrue(DemoPersistencia.conexionTransaccional(proxy,ds));
                when(c.getAutoCommit()).thenReturn(true);
                assertFalse(DemoPersistencia.conexionTransaccional(proxy,ds));
                return null;
            });
        } finally { TransactionSynchronizationManager.unbindResource(ds); }
        when(c.getAutoCommit()).thenReturn(false);
        assertFalse(DemoPersistencia.conexionTransaccional(c,ds));
    }
}
