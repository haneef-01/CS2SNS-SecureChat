import java.io.*;
import java.net.*;

public class GroupChatClient {
    public static void main(String[] args) throws IOException {
        // Server address can be given when starting the client (needed for Level 4)
        String host = args.length > 0 ? args[0] : "localhost";
        Socket clientSocket = new Socket(host, 6789);
        System.out.println("Connected to " + host + ":6789");

        BufferedReader in = new BufferedReader(new InputStreamReader(clientSocket.getInputStream()));
        PrintWriter out = new PrintWriter(clientSocket.getOutputStream(), true);
        BufferedReader keyboard = new BufferedReader(new InputStreamReader(System.in));

        // Listener thread: prints everything the server sends
        Thread listener = new Thread(() -> {
            try {
                String line;
                while ((line = in.readLine()) != null) {
                    System.out.println(line);
                }
            } catch (IOException e) {
                // connection was closed
            }
            System.out.println("Disconnected from server.");
            System.exit(0);
        });
        listener.start();

        // Main thread: sends whatever you type (username first, then messages)
        String text;
        while ((text = keyboard.readLine()) != null) {
            out.println(text);
        }

        clientSocket.close();
    }
}