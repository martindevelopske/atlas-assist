package com.atlas.voice.audiosocket;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.function.Function;

/** Accepts AudioSocket connections from Asterisk; each call runs on its own virtual thread. */
public final class AudioSocketServer implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(AudioSocketServer.class);

    private final ServerSocket serverSocket;
    private final Function<Socket, Runnable> callHandler;

    public AudioSocketServer(int port, Function<Socket, Runnable> callHandler) throws IOException {
        this.serverSocket = new ServerSocket(port);
        this.callHandler = callHandler;
    }

    public int port() {
        return serverSocket.getLocalPort();
    }

    public void serve() {
        log.info("Listening for AudioSocket calls on port {}", port());
        while (!serverSocket.isClosed()) {
            try {
                Socket socket = serverSocket.accept();
                socket.setTcpNoDelay(true);
                Thread.ofVirtual().name("call-", 0).start(callHandler.apply(socket));
            } catch (IOException e) {
                if (!serverSocket.isClosed()) {
                    log.warn("Accept failed: {}", e.getMessage());
                }
            }
        }
    }

    @Override
    public void close() throws IOException {
        serverSocket.close();
    }
}
