package ru.lab11.chat;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

public class ChatServer {

    private static final Logger logger =
            LoggerFactory.getLogger(ChatServer.class);

    private static final int PORT = 8080;

    private final ConcurrentMap<String, ClientHandler> clients =
            new ConcurrentHashMap<>();

    public static void main(String[] args) {
        new ChatServer().start();
    }

    public void start() {
        try (ServerSocket serverSocket = new ServerSocket(PORT)) {

            logger.info("Сервер запущен. Порт: {}", PORT);
            System.out.println("Сервер запущен на порту " + PORT);

            while (true) {
                Socket socket = serverSocket.accept();

                ClientHandler handler =
                        new ClientHandler(socket, this);

                Thread thread = new Thread(handler);
                thread.start();
            }

        } catch (IOException e) {
            logger.error("Ошибка работы сервера", e);
        }
    }

    public boolean addClient(String nickname,
                             ClientHandler handler) {

        return clients.putIfAbsent(nickname, handler) == null;
    }

    public void removeClient(String nickname,
                             ClientHandler handler) {

        if (nickname != null) {
            clients.remove(nickname, handler);
            logger.info("Пользователь {} отключился", nickname);
        }
    }

    public String getUsersList() {
        return String.join(",", clients.keySet());
    }

    public boolean sendPrivate(String sender,
                               String recipient,
                               String message) {

        ClientHandler target = clients.get(recipient);

        if (target == null) {
            return false;
        }

        logger.info("{} -> {}: {}", sender, recipient, message);

        target.send(
                "MSG|" + sender + "|" + recipient + "|" + message
        );

        return true;
    }

    public void broadcast(String sender, String message) {

        String formatted =
                "MSG|" + sender + "|ALL|" + message;

        for (ClientHandler client : clients.values()) {
            client.send(formatted);
        }

        logger.info("{} -> ALL: {}", sender, message);
    }
}
