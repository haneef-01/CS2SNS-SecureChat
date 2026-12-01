import java.io.*;
import java.net.*;

public class TwoWayClient {
    public static void main(String[] args) throws IOException {
        Socket clientSocket = new Socket("localhost", 6789);
        System.out.println("Connected. Type messages and press Enter (Ctrl+C to quit):");

        BufferedReader in = new BufferedReader(new InputStreamReader(clientSocket.getInputStream()));
        PrintWriter out = new PrintWriter(clientSocket.getOutputStream(), true);
        BufferedReader keyboard = new BufferedReader(new InputStreamReader(System.in));

        // Listener thread: prints whatever the server sends, the moment it arrives
        Thread listener = new Thread(() -> {
            try {
                String line;
                while ((line = in.readLine()) != null) {
                    System.out.println("Server: " + line);
                }
            } catch (IOException e) {
                // connection was closed
            }
            System.out.println("Server disconnected.");
            System.exit(0);
        });
        listener.start();

        // Main thread: sends whatever you type
        String text;
        while ((text = keyboard.readLine()) != null) {
            out.println(text);
        }

        clientSocket.close();
    }
}