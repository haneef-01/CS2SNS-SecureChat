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
import java.nio.file.Paths;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import javax.net.ssl.SSLServerSocket;
import javax.net.ssl.SSLServerSocketFactory;

/**
 * Group chat server. Accepts connections and hands each one to a
 * ClientHandler running on a fixed-size thread pool.
 *
 * Usage: ./run-server.sh [port] [--plain]
 *   (or java -Djavax.net.ssl.keyStore=... -Djavax.net.ssl.keyStorePassword=...
 *         -cp out chat.server.ChatServer [port] [--plain])
 */
public class ChatServer {

    private final int port;
    private final boolean useTls;
    private final ClientRegistry registry = new ClientRegistry();
    private final UserStore users;
    private final LoginGuard guard = new LoginGuard();
    private final ExecutorService pool = Executors.newFixedThreadPool(Protocol.MAX_CLIENTS);
    private final AtomicInteger connections = new AtomicInteger();
    private volatile boolean running = true;
    private ServerSocket serverSocket;

    public ChatServer(int port, boolean useTls, UserStore users) {
        this.port = port;
        this.useTls = useTls;
        this.users = users;
    }

    public void start() throws IOException {
        serverSocket = createServerSocket(port);
        Runtime.getRuntime().addShutdownHook(new Thread(this::stop));
        Log.info("Chat server listening on port " + port + " (all network interfaces), "
        + (useTls ? "TLS enabled " + String.join(",", Protocol.TLS_PROTOCOLS) : "PLAINTEXT - NOT ENCRYPTED"));
        while (running) {
            try {
                Socket client = serverSocket.accept();
                if (connections.incrementAndGet() > Protocol.MAX_CLIENTS) {
                    connections.decrementAndGet();
                    rejectFull(client);
                    continue;
                }
                Log.info("New connection from " + client.getRemoteSocketAddress());
                pool.execute(new ClientHandler(client, registry, users, guard, connections::decrementAndGet));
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
     * Creates the listening socket. With TLS on, this is an SSLServerSocket that
     * uses the server's certificate and private key from the keystore given by
     * the javax.net.ssl.keyStore system property. The rest of the server is unchanged:
     * an SSLSocket is still a Socket, so ClientHandler reads and writes it the same way.
     */
        protected ServerSocket createServerSocket(int port) throws IOException {
            if (!useTls) {
                return new ServerSocket(port);
            }
            SSLServerSocketFactory factory = (SSLServerSocketFactory) SSLServerSocketFactory.getDefault();
            SSLServerSocket sslServerSocket = (SSLServerSocket) factory.createServerSocket(port);
            sslServerSocket.setEnabledProtocols(Protocol.TLS_PROTOCOLS);
            return sslServerSocket;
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
        boolean useTls = true;
        for (String arg : args) {
            if (arg.equalsIgnoreCase(Protocol.PLAIN_FLAG)) {
                useTls = false;
            } else {
                try {
                    port = Integer.parseInt(arg);
                } catch (NumberFormatException e) {
                    System.err.println("Usage: ChatServer [port] [--plain]");
                    System.exit(1);
                }
            }
        }
        if (useTls && System.getProperty("javax.net.ssl.keyStore") == null) {
            System.err.println("TLS needs a keystore. Start the server with ./run-server.sh "
                    + "(or add -Djavax.net.ssl.keyStore=... -Djavax.net.ssl.keyStorePassword=...).");
            System.exit(1);
        }
        try {
            UserStore users = new UserStore(Paths.get(System.getProperty("chat.users", Protocol.DEFAULT_USERS_FILE)));
            Log.info(users.size() + " registered account(s) loaded");
            if (users.size() == 0) {
                Log.warn("No accounts yet - nobody can log in. Add one with ./add-user.sh <name>");
            }
            new ChatServer(port, useTls, users).start();
        } catch (IOException e) {
            Log.error("Could not start server on port " + port + ": " + e.getMessage());
            System.exit(1);
        }
    }
}