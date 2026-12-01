import java.io.*;
import java.net.*;

public class TwoWayServer {
    public static void main(String[] args) throws IOException {
        ServerSocket welcomeSocket = new ServerSocket(6789);
        System.out.println("Server waiting on port 6789...");

        Socket connectionSocket = welcomeSocket.accept();
        System.out.println("Client connected: " + connectionSocket.getRemoteSocketAddress());

        BufferedReader in = new BufferedReader(new InputStreamReader(connectionSocket.getInputStream()));
        PrintWriter out = new PrintWriter(connectionSocket.getOutputStream(), true);
        BufferedReader keyboard = new BufferedReader(new InputStreamReader(System.in));

        // Listener thread: prints whatever the client sends, the moment it arrives
        Thread listener = new Thread(() -> {
            try {
                String line;
                while ((line = in.readLine()) != null) {
                    System.out.println("Client: " + line);
                }
            } catch (IOException e) {
                // connection was closed
            }
            System.out.println("Client disconnected.");
            System.exit(0);
        });
        listener.start();

        // Main thread: sends whatever you type on the server side
        String text;
        while ((text = keyboard.readLine()) != null) {
            out.println(text);
        }

        connectionSocket.close();
        welcomeSocket.close();
    }
}