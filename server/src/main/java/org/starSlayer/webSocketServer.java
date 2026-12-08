package org.starSlayer;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import org.java_websocket.WebSocket;
import org.java_websocket.handshake.ClientHandshake;
import org.java_websocket.server.WebSocketServer;
import org.starSlayer.utility.Vector2;
import org.starSlayer.utility.Vector3;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class webSocketServer extends WebSocketServer {

    private final HashMap<WebSocket, Player> players = new HashMap<>();
    private final HashMap<Player, String> activeScripts = new HashMap<>();
    sandbox sandbox = new sandbox();
    public static ArrayList<String> BLOCKED = new ArrayList<>();

    public static HashMap<WebSocket, Long> timeOutHolder = new HashMap<>();
    long timeOutLimit = TimeUnit.SECONDS.toMillis(60);

    public webSocketServer(InetSocketAddress address) {
        super(address);
        BLOCKED.add("get_tree().quit()");
        BLOCKED.add("HTTPClient");
        BLOCKED.add("websocket");
        BLOCKED.add("OS");
        BLOCKED.add("HTTP");
        BLOCKED.add("FileAccess");
        BLOCKED.add("System");
        BLOCKED.add("system");

        ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
        Runnable task = () -> {
            ArrayList<WebSocket> toRemove = new ArrayList<>();
            JsonObject json = new JsonObject();
            for (WebSocket connection : players.keySet()) {
                long currentTime = System.currentTimeMillis();
                long timeout = timeOutHolder.get(connection);
                if (currentTime - timeout > timeOutLimit) {
                    toRemove.add(connection);
                    json = new JsonObject();
                    json.addProperty("type", "TIMEOUT");
                    System.out.println("Player timed out.");
                    timeOutHolder.remove(connection);
                    
                }
            }
            for (WebSocket connection : toRemove) {
                players.remove(connection);
                connection.send(json.toString());
                connection.close();
            }
        };
        scheduler.scheduleAtFixedRate(task, 0, 60, TimeUnit.SECONDS);
    }
    private static final String APIKEY = System.getenv("APIKEY");
    @Override
    public void onOpen(WebSocket conn, ClientHandshake handshake) {
        System.out.println("New connection established!");
        Player player = new Player(new Vector3(0, 0, 0), new Vector3(255, 0, 0));
        sandbox.players.put(conn,false);
        players.put(conn, player);
        timeOutHolder.put(conn,System.currentTimeMillis());
        JsonObject json = new JsonObject();
        json.addProperty("type", "JOIN");
        json.addProperty("uuid", player.uuid.toString());
        conn.send(json.toString());
        JsonArray playersJson = new JsonArray();
        JsonObject update = new JsonObject();
        for (Player instance : players.values()) {
            playersJson.add(player.convertToJson());
        }
        update.addProperty("type", "UPDATE");
        update.add("players", playersJson);

        for (Player givenPlayer : activeScripts.keySet()) {
            String code = activeScripts.get(givenPlayer);
            JsonObject scriptJson = new JsonObject();
            scriptJson.addProperty("uuid", givenPlayer.uuid.toString());
            scriptJson.addProperty("type", "CODE-BROADCAST");
            scriptJson.addProperty("code", code);
            conn.send(scriptJson.toString());
        }
    }

    @Override
    public void onClose(WebSocket conn, int code, String reason, boolean remote) {
        players.remove(conn);
        JsonObject json = new JsonObject();
        json.addProperty("type", "TIMEOUT");
        System.out.println("Player timed out.");
        timeOutHolder.remove(conn);
        conn.close();
    }

    enum MessageType {
        UPDATE,
        CHAT,
        PING,
        JOIN,
        CODE,
        NONE,
        COLOR
    }

    @Override
    public void onMessage(WebSocket conn, String message) {
        JsonObject json = JsonParser.parseString(message).getAsJsonObject();
        MessageType messageType = MessageType.NONE;
        try {
            messageType = MessageType.valueOf(json.get("type").getAsString());
        } catch (IllegalArgumentException _) {}
        timeOutHolder.put(conn,System.currentTimeMillis());
        switch (messageType) {
            case JOIN -> {
                String username = json.get("username").getAsString();
                Player player = new Player(new Vector3(0, 0, 0), new Vector3(255, 0, 0));
                players.put(conn, player);
            }
            case UPDATE -> {

                Player player = players.get(conn);
                double x = json.get("x").getAsDouble();
                double y = json.get("y").getAsDouble();
                double z = json.get("z").getAsDouble();
                Vector3 newPosition = new Vector3(x, y, z);
                boolean isLegalMove = player.isLegal(newPosition);
                try {
                    double yaw = json.get("yaw").getAsDouble();
                    double pitch = json.get("pitch").getAsDouble();
                    player.move(newPosition, new Vector2(yaw, pitch));
                } catch (Exception e) {
                    player.move(newPosition);
                }

                if (isLegalMove) {
                    JsonObject updateJson = new JsonObject();
                    updateJson.addProperty("type", "SELF-UPDATE");
                    updateJson.addProperty("uuid", player.uuid.toString());
                    updateJson.addProperty("x", player.getPosition().getX());
                    updateJson.addProperty("y", player.getPosition().getY());
                    updateJson.addProperty("z", player.getPosition().getZ());
                    updateJson.addProperty("yaw", player.getRotation().getX());
                    updateJson.addProperty("pitch", player.getRotation().getY());
                    updateJson.add("isLegal", new JsonPrimitive(isLegalMove));
                    conn.send(updateJson.toString());
                }
//                System.out.println("Player moved to: " + newPosition.toString());
            }
            case CODE ->  {
                /**
                 * Figure out who it's from, check if it's safe, check if it can compile
                 */

                Player player = players.get(conn);
                String code = json.get("code").getAsString();
                System.out.println("Code received: " + code);
                if (BLOCKED.stream().anyMatch(code::contains)) {
                    JsonObject errorJson = new JsonObject();
                    errorJson.addProperty("type", "CODE-ERROR");
                    errorJson.addProperty("output", "Your code contains blocked keywords. (OS,http,websocket, etc.)");
                    conn.send(errorJson.toString());
                    return;
                }
                if (code.contains("uneditable")) {
                    JsonObject errorJson = new JsonObject();
                    errorJson.addProperty("type", "CODE-ERROR");
                    errorJson.addProperty("output", "Your code tried to edit the uneditable.");
                    conn.send(errorJson.toString());
                    return;
                }
                System.out.println("Code is safe to run.");
                CompletableFuture<String> resultFuture = new CompletableFuture<>();





                try {
                    System.out.println("Running code: " + code);
                    sandbox.runScript(code, 20,resultFuture,conn);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
                resultFuture.thenAccept(output -> {
                   JsonObject outputJson = new JsonObject();
                   if (output.contains("TIMEOUT") || output.contains("ERROR")) {
                       outputJson.addProperty("type", "CODE-ERROR");
                   } else {
                          outputJson.addProperty("type", "CODE-OUTPUT");
                          outputJson.addProperty("code", code);
                          outputJson.addProperty("uuid", player.uuid.toString());
                          activeScripts.put(player, code);
                       //now time to ai this shit
                       if (APIKEY != null) {
                           HttpClient client = HttpClient.newHttpClient();
                           String prompt = "You are a warden checking if code is safe, if it is unsafe reply with no, if the code is safe reply with yes, only reply with one of these responses. This is for a 3D multiplayer code sharing game, if this moves the camera more than 64 units away from the original position reply no. Be thourough and check it competently ensure that you only reply with yes or no, no reasoning." + code;
                           JsonObject request = new JsonObject();
                           request.addProperty("model", "qwen/qwen4-35b-a3b");
                           JsonObject userMessage = new JsonObject();
                           userMessage.addProperty("role", "user");
                           userMessage.addProperty("content", prompt);
                           JsonArray messages = new JsonArray();
                           messages.add(userMessage);
                           request.add("messages",messages);
                           HttpRequest httpRequest = HttpRequest.newBuilder()
                                   .uri(URI.create("https://ai.hackclub.com/proxy/v1/chat/completions"))
                                   .header("Authorization", "Bearer " + APIKEY)
                                   .header("Content-Type", "application/json")
                                   .POST(HttpRequest.BodyPublishers.ofString(request.toString()))
                                   .build();
                           HttpResponse<String> response = null;
                           try {
                               response = client.send(httpRequest, HttpResponse.BodyHandlers.ofString());
                           } catch (IOException e) {
                               throw new RuntimeException(e);
                           } catch (InterruptedException e) {
                               throw new RuntimeException(e);
                           }
                           System.out.println("Status: " + response.statusCode());
                           System.out.println("Response: " + response.body());
                           if (response.body() != null) {
                               if (response.body().contains("is not safe")) {
                                   JsonObject errorJson = new JsonObject();
                                   errorJson.addProperty("type", "CODE-ERROR");
                                   errorJson.addProperty("output", "Your code is unsafe, it may contain malicious code or be harmful to the people around you.");
                                   conn.send(errorJson.toString());
                                   return;
                               }
                           }
                       }


                          for (WebSocket connection : players.keySet()) {
                              if (players.get(connection).equals(player)) {
                                  continue; // Skip the player who sent the code
                              }
                              JsonObject broadcastJson = new JsonObject();
                              broadcastJson.addProperty("type", "CODE-BROADCAST");
                              broadcastJson.addProperty("uuid", player.uuid.toString());
                              broadcastJson.addProperty("code", code);
                              connection.send(broadcastJson.toString());
                          }
                   }
                   outputJson.addProperty("output", output);
                   conn.send(outputJson.toString());
                });
            }
            case NONE -> {

            }
            case COLOR -> {
                Player player = players.get(conn);
                double r = json.get("r").getAsDouble();
                double g = json.get("g").getAsDouble();
                double b = json.get("b").getAsDouble();
                Vector3 color = new Vector3(r, g, b);
                player.setColor(color);
            }
        }
        JsonObject update = new JsonObject();
        JsonArray playersJson = new JsonArray();
        for (Player player : players.values()) {
            playersJson.add(player.convertToJson());
        }
        update.addProperty("type", "UPDATE");
        update.add("players", playersJson);
        conn.send(update.toString());
    }

    @Override
    public void onError(WebSocket conn, Exception ex) {
        System.err.println("WebSocket error: " + ex);
        ex.printStackTrace();
    }

    @Override
    public void onStart() {
        System.out.println("WebSocket server started.");

    }
}
