import java.io.*;
import java.net.*;

public class EchoServer {
    public static void main(String[] args) throws IOException {
        ServerSocket welcomeSocket = new ServerSocket(6789);
        System.out.println("Server waiting on port 6789...");

        Socket connectionSocket = welcomeSocket.accept();
        System.out.println("Client connected: " + connectionSocket.getRemoteSocketAddress());

        BufferedReader in = new BufferedReader(new InputStreamReader(connectionSocket.getInputStream()));
        PrintWriter out = new PrintWriter(connectionSocket.getOutputStream(), true);

        String line;
        while ((line = in.readLine()) != null) {
            System.out.println("Received: " + line);
            out.println("Server got: " + line);
        }

        System.out.println("Client disconnected.");
        connectionSocket.close();
        welcomeSocket.close();
    }
}

