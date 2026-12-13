package com.fredy.risks_service.config;

import com.fredy.risks_service.client.bureau.BureauClient;
import com.fredy.risks_service.client.bureau.BureauReport;
import com.fredy.risks_service.client.bureau.SimulatedBureauClient;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BureauConfigTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-05T15:00:00Z"), ZoneOffset.UTC);

    @Test
    void simulatedProviderIsRefusedInProduction() {
        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> BureauConfig.create("simulated", true, CLOCK));
        assertTrue(exception.getMessage().contains("producción"));
    }

    @Test
    void unknownOrMissingProviderIsRefused() {
        assertThrows(IllegalStateException.class, () -> BureauConfig.create("transunion", false, CLOCK));
        assertThrows(IllegalStateException.class, () -> BureauConfig.create("", false, CLOCK));
    }

    @Test
    void simulatedBureauIsDeterministicAndMarked() {
        BureauClient bureau = BureauConfig.create("simulated", false, CLOCK);
        assertInstanceOf(SimulatedBureauClient.class, bureau);

        BureauReport first = bureau.fetch("1.020.304.050");
        BureauReport second = bureau.fetch("1020304050");

        assertEquals(first.score(), second.score());
        assertEquals(BureauReport.SIMULATED, first.source());
        assertEquals(Instant.parse("2026-12-05T15:00:00Z"), first.consultedAt());
    }

    @Test
    void simulatedScoresStayInRangeAndIncludeNoHistoryCases() {
        BureauClient bureau = new SimulatedBureauClient(CLOCK);
        int[] scores = IntStream.range(0, 2000).map(i -> bureau.fetch("DOC" + i).score()).toArray();

        assertTrue(IntStream.of(scores).allMatch(score -> score == 0 || (score >= 150 && score <= 999)));
        assertTrue(IntStream.of(scores).anyMatch(score -> score == 0));
        assertTrue(IntStream.of(scores).anyMatch(score -> score > 850));
        assertThrows(IllegalArgumentException.class, () -> bureau.fetch(" "));
    }
}
