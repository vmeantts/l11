package ru.lab11.chat;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

public class ClientHandler implements Runnable {

    private static final Logger logger =
            LoggerFactory.getLogger(ClientHandler.class);

    private final Socket socket;
    private final ChatServer server;

    private PrintWriter out;
    private String nickname;

    public ClientHandler(Socket socket, ChatServer server) {
        this.socket = socket;
        this.server = server;
    }

    @Override
    public void run() {

        try (
                socket;
                BufferedReader in = new BufferedReader(
                        new InputStreamReader(
                                socket.getInputStream(),
                                StandardCharsets.UTF_8
                        )
                )
        ) {

            out = new PrintWriter(
                    socket.getOutputStream(),
                    true,
                    StandardCharsets.UTF_8
            );

            String firstLine = in.readLine();

            if (firstLine == null ||
                    !firstLine.startsWith("NICK|")) {

                send("ERROR|Необходимо указать никнейм");
                return;
            }

            nickname = firstLine.substring(5).trim();

            if (nickname.isBlank()
                    || nickname.contains("|")
                    || nickname.length() > 20) {

                send("ERROR|Некорректный никнейм");
                return;
            }

            if (!server.addClient(nickname, this)) {
                send("ERROR|Этот никнейм уже занят");
                return;
            }

            logger.info("Пользователь {} подключился", nickname);

            send("INFO|Вы подключились как " + nickname);

            String line;

            while ((line = in.readLine()) != null) {
                handleCommand(line);
            }

        } catch (IOException e) {

            logger.warn(
                    "Соединение с пользователем {} прервано: {}",
                    nickname,
                    e.getMessage()
            );

        } finally {
            server.removeClient(nickname, this);
        }
    }

    private void handleCommand(String line) {

        if (line.equals("LIST")) {
            send("USERS|" + server.getUsersList());
            return;
        }

        if (line.equals("QUIT")) {
            try {
                socket.close();
            } catch (IOException e) {
                logger.warn(
                        "Ошибка закрытия соединения пользователя {}",
                        nickname,
                        e
                );
            }
            return;
        }

        if (line.startsWith("PRIVATE|")) {

            String[] parts = line.split("\\|", 3);

            if (parts.length != 3
                    || parts[1].isBlank()
                    || parts[2].isBlank()) {

                send("ERROR|Некорректный формат личного сообщения");
                logger.warn(
                        "Некорректное личное сообщение от {}",
                        nickname
                );
                return;
            }

            boolean sent = server.sendPrivate(
                    nickname,
                    parts[1].trim(),
                    parts[2]
            );

            if (!sent) {
                send("ERROR|Пользователь не найден: " + parts[1]);

                logger.warn(
                        "Пользователь {} пытался написать {}",
                        nickname,
                        parts[1]
                );
            }

            return;
        }

        if (line.startsWith("ALL|")) {

            String message = line.substring(4);

            if (message.isBlank()) {
                send("ERROR|Сообщение не должно быть пустым");
                logger.warn(
                        "Пустое широковещательное сообщение от {}",
                        nickname
                );
                return;
            }

            server.broadcast(nickname, message);
            return;
        }

        send("ERROR|Неизвестная команда");

        logger.warn(
                "Неизвестная команда от {}: {}",
                nickname,
                line
        );
    }

    public synchronized void send(String message) {

        if (out != null) {
            out.println(message);
        }
    }
}
