package nro.models.network;

import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.net.Socket;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import nro.models.interfaces.IMessageHandler;
import nro.models.interfaces.IMessageSendCollect;
import nro.models.interfaces.ISession;
import nro.models.server.ConnectionGuardService;

public final class Collector implements Runnable {

    private ISession session;
    private DataInputStream dis;
    private IMessageSendCollect collect;
    private IMessageHandler messageHandler;

    public Collector(ISession session, Socket socket) {
        this.session = session;
        this.setSocket(socket);
    }

    public Collector setSocket(Socket socket) {
        try {
            this.dis = new DataInputStream(socket.getInputStream());
        } catch (IOException ignored) {
        }
        return this;
    }

    @Override
    public void run() {
        try {
            while (this.session != null && this.session.isConnected() && this.dis != null) {
                Message msg = null;
                try {
                    msg = this.collect.readMessage(this.session, this.dis);

                    // Chặn packet flood trước khi dispatch sang gameplay logic.
                    if (this.session instanceof MySession) {
                        if (!ConnectionGuardService.gI().onMessage((MySession) this.session, msg.command)) {
                            break;
                        }
                    }

                    if (msg.command == -27) {
                        this.session.sendKey();
                    } else if (this.messageHandler != null) {
                        this.messageHandler.onMessage(this.session, msg);
                    }
                } finally {
                    if (msg != null) {
                        try {
                            msg.cleanup();
                        } catch (Exception ignored) {
                        }
                    }
                }
            }
        } catch (EOFException | SocketTimeoutException | SocketException ignored) {
            // Client tat game, mat mang, doi tab/doi scene, hoac socket timeout: day la disconnect binh thuong.
            // Khong in stacktrace de tranh spam console.
        } catch (IOException ignored) {
            // Cac loi doc socket nhu "connection attempt failed" / "connection reset" la disconnect binh thuong.
            // Khong in stacktrace de console server sach hon.
        } catch (Exception exception) {
            // Chi log loi gameplay/packet bat thuong, khong log cac loi mang binh thuong o tren.
            exception.printStackTrace();
        } finally {
            ISession currentSession = this.session;
            if (currentSession != null) {
                try {
                    Network.gI().getAcceptHandler().sessionDisconnect(currentSession);
                } catch (Exception ignored) {
                }
                try {
                    currentSession.disconnect();
                } catch (Exception ignored) {
                }
            }
        }
    }

    public void setCollect(IMessageSendCollect collect) {
        this.collect = collect;
    }

    public void setMessageHandler(IMessageHandler handler) {
        this.messageHandler = handler;
    }

    public void close() {
        if (this.dis != null) {
            try {
                this.dis.close();
            } catch (IOException ignored) {
            }
        }
    }

    public void dispose() {
        this.session = null;
        this.dis = null;
        this.collect = null;
        this.messageHandler = null;
    }
}
