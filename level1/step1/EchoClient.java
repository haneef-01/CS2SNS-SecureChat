import java.io.*;
import java.net.*;

public class EchoClient {
    public static void main(String[] args) throws IOException {
        Socket clientSocket = new Socket("localhost", 6789);

        BufferedReader in = new BufferedReader(new InputStreamReader(clientSocket.getInputStream()));
        PrintWriter out = new PrintWriter(clientSocket.getOutputStream(), true);
        BufferedReader keyboard = new BufferedReader(new InputStreamReader(System.in));

        System.out.println("Connected. Type a message and press Enter (Ctrl+C to quit):");
        String text;
        while ((text = keyboard.readLine()) != null) {
            out.println(text);
            System.out.println(in.readLine());
        }

        clientSocket.close();
    }
}