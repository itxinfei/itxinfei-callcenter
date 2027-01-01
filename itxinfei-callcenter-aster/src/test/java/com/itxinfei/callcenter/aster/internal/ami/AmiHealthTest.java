package com.itxinfei.callcenter.aster.internal.ami;

import org.asteriskjava.manager.ManagerConnection;
import org.asteriskjava.manager.ManagerConnectionState;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import com.itxinfei.callcenter.aster.config.CallcenterAmiHealthProperties;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * AMI 健康检查口径：已连接不折腾、断连必重连、重连失败不抛给调度线程。
 *
 * @author itxinfei（心飞为你飞）
 */
@ExtendWith(MockitoExtension.class)
class AmiHealthTest {

    @Mock
    private ObjectProvider<ManagerConnection> connectionProvider;
    @Mock
    private ManagerConnection connection;

    private CallcenterAmiHealthProperties props() {
        CallcenterAmiHealthProperties properties = new CallcenterAmiHealthProperties();
        properties.setEnabled(true);
        return properties;
    }

    private AmiHealth health() {
        when(connectionProvider.getIfAvailable()).thenReturn(connection);
        return new AmiHealth(connectionProvider, props());
    }

    @Test
    void connectedConnectionIsNotTouched() throws Exception {
        when(connection.getState()).thenReturn(ManagerConnectionState.CONNECTED);

        AmiHealth amiHealth = health();
        amiHealth.check();

        verify(connection, never()).logoff();
        verify(connection, never()).login();
        org.junit.jupiter.api.Assertions.assertEquals(0L, amiHealth.getReconnectAttempts());
    }

    @Test
    void disconnectedConnectionIsLoggedOutAndBackIn() throws Exception {
        // 第一次探活看到断连，重连后回到 CONNECTED
        when(connection.getState()).thenReturn(ManagerConnectionState.DISCONNECTED, ManagerConnectionState.CONNECTED);

        AmiHealth amiHealth = health();
        amiHealth.check();

        verify(connection).logoff();
        verify(connection).login();
        org.junit.jupiter.api.Assertions.assertEquals(1L, amiHealth.getReconnectAttempts());
        org.junit.jupiter.api.Assertions.assertEquals(1L, amiHealth.getReconnectSuccesses());
    }

    @Test
    void failedReconnectIsCountedButNotThrown() throws Exception {
        when(connection.getState()).thenReturn(ManagerConnectionState.DISCONNECTED);
        doThrow(new IllegalStateException("ami down")).when(connection).login();

        AmiHealth amiHealth = health();
        amiHealth.check();

        verify(connection).login();
        org.junit.jupiter.api.Assertions.assertEquals(1L, amiHealth.getReconnectAttempts());
        org.junit.jupiter.api.Assertions.assertEquals(0L, amiHealth.getReconnectSuccesses());
    }

    @Test
    void logoffFailureDoesNotBlockLogin() throws Exception {
        when(connection.getState()).thenReturn(ManagerConnectionState.DISCONNECTED, ManagerConnectionState.CONNECTED);
        doThrow(new IllegalStateException("already dead")).when(connection).logoff();

        AmiHealth amiHealth = health();
        amiHealth.check();

        verify(connection, times(1)).login();
        org.junit.jupiter.api.Assertions.assertEquals(1L, amiHealth.getReconnectSuccesses());
    }

    @Test
    void disabledCheckSkipsEverything() throws Exception {
        CallcenterAmiHealthProperties properties = props();
        properties.setEnabled(false);

        new AmiHealth(connectionProvider, properties).check();

        verify(connection, never()).getState();
    }
}
