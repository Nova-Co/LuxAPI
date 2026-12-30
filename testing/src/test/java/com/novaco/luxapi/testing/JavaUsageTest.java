package com.novaco.luxapi.testing;

import com.novaco.luxapi.commons.LuxAPI;
import com.novaco.luxapi.commons.event.player.PlayerJoinEvent;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class JavaUsageTest {

    @Test
    void theModuleReadsWellFromJava() {
        try (LuxTestServer server = new LuxTestServer()) {
            List<PlayerJoinEvent> joins = server.record(PlayerJoinEvent.class);
            FakeLuxPlayer ash = server.join("Ash");
            FakeLuxPlayer misty = server.join(new FakeLuxPlayer("Misty"));

            LuxAPI.INSTANCE.getScheduler().run(() -> ash.sendMessage("Hello"));
            server.getScheduler().tick();
            server.getScheduler().tickUntil(() -> true);

            assertEquals(List.of("Hello"), ash.getMessages());
            assertEquals(2, joins.size());
            assertSame(misty, joins.get(1).getPlayer());
        }
    }
}
