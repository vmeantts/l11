package ru.lab11.chat;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

public class ChatClient {

    private static final String HOST = "localhost";
    private static final int PORT = 8080;

    private final BlockingQueue<String> serverResponses =
            new LinkedBlockingQueue<>();

    private volatile boolean running = true;

    private PrintWriter out;

    public static void main(String[] args) {
        new ChatClient().start();
    }

    public void start() {

        try (
                Scanner scanner = new Scanner(System.in);
                Socket socket = new Socket(HOST, PORT);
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

            System.out.print("Введите никнейм: ");
            String nickname = scanner.nextLine().trim();

            if (nickname.isBlank()
                    || nickname.contains("|")
                    || nickname.length() > 20) {

                System.out.println("Некорректный никнейм.");
                return;
            }

            out.println("NICK|" + nickname);

            String firstResponse = in.readLine();

            if (firstResponse == null) {
                System.out.println("Сервер закрыл соединение.");
                return;
            }

            if (firstResponse.startsWith("ERROR|")) {
                System.out.println(firstResponse.substring(6));
                return;
            }

            System.out.println(firstResponse.substring(5));

            Thread listener = new Thread(
                    () -> listenToServer(in)
            );

            listener.setDaemon(true);
            listener.start();

            while (running) {

                System.out.println();
                System.out.println("1 — Личное сообщение");
                System.out.println("2 — Сообщение всем");
                System.out.println("0 — Выход");

                System.out.print("Ваш выбор: ");

                String choice = scanner.nextLine().trim();

                switch (choice) {

                    case "1" ->
                            sendPrivateMessage(scanner);

                    case "2" ->
                            sendBroadcastMessage(scanner);

                    case "0" -> {
                        out.println("QUIT");
                        running = false;
                    }

                    default ->
                            System.out.println("Нет такого пункта.");
                }
            }

            System.out.println("Вы отключились от чата.");

        } catch (IOException e) {

            System.out.println(
                    "Не удалось подключиться к серверу: "
                            + e.getMessage()
            );

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();
            System.out.println("Работа клиента прервана.");
        }
    }

    private void sendPrivateMessage(Scanner scanner)
            throws InterruptedException {

        out.println("LIST");

        String response = serverResponses.take();

        if (!response.startsWith("USERS|")) {
            System.out.println(response);
            return;
        }

        String users = response.substring(6);

        if (users.isBlank()) {
            System.out.println(
                    "Нет подключённых пользователей."
            );
            return;
        }

        String[] names = users.split(",");

        System.out.println("Подключённые пользователи:");

        for (int i = 0; i < names.length; i++) {
            System.out.println(
                    (i + 1) + " — " + names[i]
            );
        }

        System.out.print("Введите никнейм получателя: ");
        String recipient = scanner.nextLine().trim();

        System.out.print("Введите сообщение: ");
        String message = scanner.nextLine();

        if (recipient.isBlank() || message.isBlank()) {
            System.out.println(
                    "Получатель и сообщение не должны быть пустыми."
            );
            return;
        }

        out.println(
                "PRIVATE|" + recipient + "|" + message
        );

        System.out.println("Сообщение отправлено на сервер.");
    }

    private void sendBroadcastMessage(Scanner scanner) {

        System.out.print("Введите сообщение для всех: ");

        String message = scanner.nextLine();

        if (message.isBlank()) {
            System.out.println(
                    "Сообщение не должно быть пустым."
            );
            return;
        }

        out.println("ALL|" + message);
    }

    private void listenToServer(BufferedReader in) {

        try {

            String line;

            while (running && (line = in.readLine()) != null) {

                if (line.startsWith("USERS|")) {

                    serverResponses.put(line);

                } else if (line.startsWith("MSG|")) {

                    String[] parts = line.split("\\|", 4);

                    if (parts.length == 4) {

                        System.out.println(
                                "\n[" + parts[1]
                                        + " -> " + parts[2]
                                        + "]: " + parts[3]
                        );
                    }

                } else if (line.startsWith("ERROR|")) {

                    System.out.println(
                            line.substring(6)
                    );

                } else if (line.startsWith("INFO|")) {

                    System.out.println(
                            line.substring(5)
                    );
                }
            }

        } catch (IOException | InterruptedException e) {

            if (running) {
                System.out.println(
                        "Соединение с сервером потеряно."
                );
            }

            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
        }
    }
}
