package chat.server;

import chat.common.Log;
import chat.common.Protocol;

import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Group chat server. Accepts connections and hands each one to a
 * ClientHandler running on a fixed-size thread pool.
 *
 * Usage: java -cp out chat.server.ChatServer [port]
 */
public class ChatServer {

    private final int port;
    private final ClientRegistry registry = new ClientRegistry();
    private final ExecutorService pool = Executors.newFixedThreadPool(Protocol.MAX_CLIENTS);
    private final AtomicInteger connections = new AtomicInteger();
    private volatile boolean running = true;
    private ServerSocket serverSocket;

    public ChatServer(int port) {
        this.port = port;
    }

    public void start() throws IOException {
        serverSocket = createServerSocket(port);
        Runtime.getRuntime().addShutdownHook(new Thread(this::stop));
        Log.info("Chat server listening on port " + port + " (all network interfaces)");

        while (running) {
            try {
                Socket client = serverSocket.accept();
                if (connections.incrementAndGet() > Protocol.MAX_CLIENTS) {
                    connections.decrementAndGet();
                    rejectFull(client);
                    continue;
                }
                Log.info("New connection from " + client.getRemoteSocketAddress());
                pool.execute(new ClientHandler(client, registry, connections::decrementAndGet));
            } catch (SocketException e) {
                if (running) {
                    Log.error("Socket error: " + e.getMessage());
                }
            } catch (IOException e) {
                Log.error("Failed to accept connection: " + e.getMessage());
            }
        }
    }

    /**
     * Creates the listening socket. Kept separate so Level 2 can swap in an
     * SSLServerSocket without touching the rest of the server.
     */
    protected ServerSocket createServerSocket(int port) throws IOException {
        return new ServerSocket(port);
    }

    private void rejectFull(Socket client) {
        Log.warn("Server full, rejecting " + client.getRemoteSocketAddress());
        try (Socket c = client;
             PrintWriter out = new PrintWriter(new OutputStreamWriter(c.getOutputStream(), StandardCharsets.UTF_8), true)) {
            out.println(Protocol.errorLine("Server is full, please try again later"));
        } catch (IOException ignored) {
            // client already gone
        }
    }

    public void stop() {
        if (!running) {
            return;
        }
        running = false;
        Log.info("Shutting down server...");
        registry.broadcast(Protocol.systemLine("Server is shutting down"));
        try {
            if (serverSocket != null) {
                serverSocket.close();
            }
        } catch (IOException ignored) {
            // closing anyway
        }
        pool.shutdownNow();
        try {
            pool.awaitTermination(2, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public static void main(String[] args) {
        int port = Protocol.DEFAULT_PORT;
        if (args.length > 0) {
            try {
                port = Integer.parseInt(args[0]);
            } catch (NumberFormatException e) {
                System.err.println("Port must be a number. Usage: ChatServer [port]");
                System.exit(1);
            }
        }
        try {
            new ChatServer(port).start();
        } catch (IOException e) {
            Log.error("Could not start server on port " + port + ": " + e.getMessage());
            System.exit(1);
        }
    }
}