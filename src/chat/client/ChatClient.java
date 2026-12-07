package chat.client;

import chat.common.Protocol;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.ConnectException;
import java.net.Socket;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;

/**
 * Text-based chat client. One thread reads what the user types and sends it;
 * a second "listener" thread prints everything the server sends, so incoming
 * messages appear even while the user is typing.
 *
 * Usage: java -cp out chat.client.ChatClient [host] [port]
 */
public class ChatClient {

    private final String host;
    private final int port;

    public ChatClient(String host, int port) {
        this.host = host;
        this.port = port;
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

    /** Opens the connection. Level 2 swaps this for an SSLSocket. */
    protected Socket createSocket(String host, int port) throws IOException {
        return new Socket(host, port);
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
        String host = args.length > 0 ? args[0] : Protocol.DEFAULT_HOST;
        int port = Protocol.DEFAULT_PORT;
        if (args.length > 1) {
            try {
                port = Integer.parseInt(args[1]);
            } catch (NumberFormatException e) {
                System.err.println("Port must be a number. Usage: ChatClient [host] [port]");
                System.exit(1);
            }
        }
        try {
            new ChatClient(host, port).start();
        } catch (ConnectException e) {
            System.err.println("Could not connect to " + host + ":" + port + " - is the server running and the port open?");
        } catch (UnknownHostException e) {
            System.err.println("Unknown host: " + host);
        } catch (IOException e) {
            System.err.println("Connection error: " + e.getMessage());
        }
    }
}