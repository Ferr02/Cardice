package com.cardice.cardice_backend;

import com.cardice.cardice_backend.dto.Dtos.BggDetails;
import com.cardice.cardice_backend.dto.Dtos.BggGame;
import com.cardice.cardice_backend.service.BggService;

import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** Cerca i fitxa contra un BGG fals en local, amb respostes d'exemple. */
class BggDetailsTest {

    private static final String SEARCH = """
            <items total="1"><item type="boardgame" id="13">
              <name type="primary" value="Catan"/><yearpublished value="1995"/>
            </item></items>
            """;

    private static final String THING = """
            <items><item type="boardgame" id="13">
              <thumbnail>https://example.test/mini.jpg</thumbnail>
              <image>https://example.test/gran.jpg</image>
              <name type="primary" value="Catan"/>
              <description>Trade &amp;amp; build&amp;#10;an island</description>
              <yearpublished value="1995"/><minplayers value="3"/><maxplayers value="4"/>
              <playingtime value="120"/><minage value="0"/>
              <link type="boardgamedesigner" id="11" value="Klaus Teuber"/>
              <link type="boardgamecategory" id="1" value="Negotiation"/>
              <statistics><ratings><average value="7.0912"/><averageweight value="2.2801"/></ratings></statistics>
            </item></items>
            """;

    @Test
    void searchHasPhotoAndAuthorAndDetailsAreCached() throws Exception {
        List<String> calls = new ArrayList<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            calls.add(exchange.getRequestURI().toString());
            String xml = exchange.getRequestURI().getPath().endsWith("/search") ? SEARCH : THING;
            byte[] body = xml.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/xml;charset=utf-8");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        try {
            BggService service = new BggService("token", "http://127.0.0.1:" + server.getAddress().getPort());

            BggGame game = service.search("catan").get(0);
            assertEquals(new BggGame(13, "Catan", 1995, "https://example.test/mini.jpg",
                    List.of("Klaus Teuber")), game);

            BggDetails details = service.game(13);
            assertEquals("Trade & build\nan island", details.description());
            assertEquals(3, details.minPlayers());
            assertEquals(120, details.playingTime());
            assertNull(details.minAge());
            assertEquals(7.1, details.rating());
            assertEquals(2.3, details.weight());
            assertEquals(List.of("Negotiation"), details.categories());

            // La fitxa ja estava guardada: només hi ha la cerca i una crida a "thing".
            assertEquals(2, calls.size());
            assertEquals("/thing?id=13&stats=1", calls.get(1));
        } finally {
            server.stop(0);
        }
    }
}
