package chat.client;

import chat.common.Protocol;
import java.io.BufferedReader;
import java.io.Console;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.ConnectException;
import java.net.Socket;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import javax.net.ssl.SSLException;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSession;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

/**
 * Text-based chat client. One thread reads what the user types and sends it;
 * a second "listener" thread prints everything the server sends, so incoming
 * messages appear even while the user is typing.
 *
 * Usage: ./run-client.sh [host] [port] [--plain]
 *   (or java -Djavax.net.ssl.trustStore=... -Djavax.net.ssl.trustStorePassword=...
 *         -cp out chat.client.ChatClient [host] [port] [--plain])
 */
public class ChatClient {

    private final String host;
    private final int port;
    private final boolean useTls;

    public ChatClient(String host, int port, boolean useTls) {
        this.host = host;
        this.port = port;
        this.useTls = useTls;
    }

    public void start() throws IOException {
        try (Socket socket = createSocket(host, port);
             BufferedReader in = new BufferedReader(
                     new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
             PrintWriter out = new PrintWriter(
                     new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);
             BufferedReader console = new BufferedReader(
                     new InputStreamReader(System.in, StandardCharsets.UTF_8))) {

            System.out.println("Connected to " + host + ":" + port);
            // Level 3: log in first (username + hidden password), then start chatting.
            if (!login(in, out, console)) {
                return;
            }

            Thread listener = new Thread(() -> listen(in), "server-listener");
            listener.setDaemon(true);
            listener.start();

            String input;
            while ((input = console.readLine()) != null) {
                out.println(input);
                if (input.trim().equalsIgnoreCase(Protocol.CMD_QUIT)) {
                    listener.join(1000); // let the goodbye message print
                    break;
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Level 3: answers the server's login prompts on the main thread, before the listener
     * starts, so the password can be typed without being shown on screen.
     * @return true once the server accepts the login.
     */
        private boolean login(BufferedReader in, PrintWriter out, BufferedReader keyboard) throws IOException {
            String line;
            while ((line = in.readLine()) != null) {
                String type = line.split(" ", 2)[0];
                if (type.equals(Protocol.NAME_REQUEST)) {
                    System.out.print("Username: ");
                    System.out.flush();
                    String name = keyboard.readLine();
                    if (name == null) {
                        return false;
                    }
                    out.println(name);
                } else if (type.equals(Protocol.PASS_REQUEST)) {
                    char[] password = readPassword(keyboard);
                    if (password == null) {
                        return false;
                    }
                    out.println(new String(password));
                    Arrays.fill(password, '\0'); // wipe it from memory
                } else {
                    display(line);
                    if (type.equals(Protocol.NAME_ACCEPTED)) {
                        return true;
                    }
                }
            }
            System.out.println("Disconnected from server.");
            return false;
        }
    
        /** Hides the password while typing when running in a real terminal. */
        private static char[] readPassword(BufferedReader keyboard) throws IOException {
            Console console = System.console();
            if (console != null) {
                return console.readPassword("Password: ");
            }
            System.out.print("Password: ");
            System.out.flush();
            String line = keyboard.readLine();
            return line == null ? null : line.toCharArray();
        }

    /**
     * Opens the connection. With TLS on, the client:
     *  - only allows TLS 1.3,
     *  - checks the server's certificate against the truststore (javax.net.ssl.trustStore),
     *  - checks the certificate was issued for the host we asked for (hostname verification),
     * so a fake server cannot pretend to be the real one.
     */
        protected Socket createSocket(String host, int port) throws IOException {
            if (!useTls) {
                System.out.println("WARNING: plaintext mode - messages are NOT encrypted.");
                return new Socket(host, port);
            }
            SSLSocketFactory factory = (SSLSocketFactory) SSLSocketFactory.getDefault();
            SSLSocket socket = (SSLSocket) factory.createSocket(host, port);
            socket.setEnabledProtocols(Protocol.TLS_PROTOCOLS);
            SSLParameters params = socket.getSSLParameters();
            params.setEndpointIdentificationAlgorithm("HTTPS"); // certificate must match the host name/IP
            socket.setSSLParameters(params);
            socket.startHandshake();
            SSLSession session = socket.getSession();
            System.out.println("Secure connection: " + session.getProtocol() + ", " + session.getCipherSuite());
            return socket;
        }

    private void listen(BufferedReader in) {
        try {
            String line;
            while ((line = in.readLine()) != null) {
                display(line);
            }
        } catch (IOException e) {
            // socket closed
        }
        System.out.println("Disconnected from server.");
        System.exit(0);
    }

    /** Turns protocol lines into readable text for the user. */
    private void display(String line) {
        String[] parts = line.split(" ", 2);
        String type = parts[0];
        String rest = parts.length > 1 ? parts[1] : "";

        switch (type) {
            case Protocol.NAME_REQUEST:
                System.out.print("Enter a username (" + Protocol.USERNAME_RULE + "): ");
                System.out.flush();
                break;
            case Protocol.NAME_ACCEPTED:
                System.out.println("Welcome, " + rest + "! Type a message and press Enter. /help for commands.");
                break;
            case Protocol.CHAT: {
                String[] msg = rest.split(" ", 3); // time, name, text
                if (msg.length == 3) {
                    System.out.println("[" + msg[0] + "] " + msg[1] + ": " + msg[2]);
                } else {
                    System.out.println(rest);
                }
                break;
            }
            case Protocol.SYSTEM:
                System.out.println("*** " + rest + " ***");
                break;
            case Protocol.ERROR:
                System.out.println("[!] " + rest);
                break;
            default:
                System.out.println(line);
        }
    }

    public static void main(String[] args) {
        String host = Protocol.DEFAULT_HOST;
        int port = Protocol.DEFAULT_PORT;
        boolean useTls = true;
        int position = 0;
        for (String arg : args) {
            if (arg.equalsIgnoreCase(Protocol.PLAIN_FLAG)) {
                useTls = false;
            } else if (position == 0) {
                host = arg;
                position++;
            } else {
                try {
                    port = Integer.parseInt(arg);
                } catch (NumberFormatException e) {
                    System.err.println("Usage: ChatClient [host] [port] [--plain]");
                    System.exit(1);
                }
            }
        }
        try {
            new ChatClient(host, port, useTls).start();
        } catch (ConnectException e) {
            System.err.println("Could not connect to " + host + ":" + port + " - is the server running and the port open?");
        } catch (SSLException e) {
            System.err.println("Secure connection failed: " + e.getMessage());
            System.err.println("The server's certificate is not trusted, does not match '" + host
                    + "', or the server is not using TLS.");
        } catch (UnknownHostException e) {
            System.err.println("Unknown host: " + host);
        } catch (IOException e) {
            System.err.println("Connection error: " + e.getMessage());
        }
    }
}