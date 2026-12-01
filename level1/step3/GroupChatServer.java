import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

public class GroupChatServer {
    // Everyone currently in the chat: username -> their handler.
    // ConcurrentHashMap is thread-safe, because many client threads use it at once.
    static final Map<String, ClientHandler> clients = new ConcurrentHashMap<>();

    public static void main(String[] args) throws IOException {
        ServerSocket welcomeSocket = new ServerSocket(6789);
        System.out.println("Group chat server running on port 6789...");

        // Keep accepting new clients forever; each one gets its own thread
        while (true) {
            Socket connectionSocket = welcomeSocket.accept();
            System.out.println("New connection from " + connectionSocket.getRemoteSocketAddress());
            new Thread(new ClientHandler(connectionSocket)).start();
        }
    }

    // Send a message to every connected user
    static void broadcast(String message) {
        for (ClientHandler client : clients.values()) {
            client.send(message);
        }
    }

    // Runs on its own thread, one per connected client
    static class ClientHandler implements Runnable {
        private final Socket socket;
        private PrintWriter out;
        private String username;

        ClientHandler(Socket socket) {
            this.socket = socket;
        }

        public void run() {
            try {
                BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                out = new PrintWriter(socket.getOutputStream(), true);

                // 1. Join: keep asking until the user picks a free username
                while (true) {
                    out.println("Enter your username:");
                    String name = in.readLine();
                    if (name == null) {
                        return; // left before joining
                    }
                    name = name.trim();
                    if (name.isEmpty()) {
                        out.println("Username cannot be empty.");
                    } else if (clients.putIfAbsent(name, this) != null) {
                        out.println("Username '" + name + "' is taken, try another.");
                    } else {
                        username = name;
                        break;
                    }
                }
                out.println("Welcome " + username + "! Type /quit to leave.");
                broadcast("*** " + username + " joined the chat ***");
                System.out.println(username + " joined");

                // 2. Chat: send every message to everyone, with the sender's name
                String line;
                while ((line = in.readLine()) != null) {
                    line = line.trim();
                    if (line.isEmpty()) {
                        continue; // ignore empty messages
                    }
                    if (line.equalsIgnoreCase("/quit")) {
                        break;
                    }
                    broadcast(username + ": " + line);
                }
            } catch (IOException e) {
                System.out.println("Connection error: " + e.getMessage());
            } finally {
                // 3. Leave: always clean up, even if the client crashed
                if (username != null) {
                    clients.remove(username);
                    broadcast("*** " + username + " left the chat ***");
                    System.out.println(username + " left");
                }
                try {
                    socket.close();
                } catch (IOException ignored) {
                }
            }
        }

        // synchronized: two threads could try to send to this client at the same moment
        synchronized void send(String message) {
            out.println(message);
        }
    }
}