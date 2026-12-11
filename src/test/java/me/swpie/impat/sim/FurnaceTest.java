package me.swpie.impat.sim;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static me.swpie.impat.sim.Furnace.Kind.BLOOMERY;
import static me.swpie.impat.sim.Furnace.Kind.ROASTER;
import static org.junit.jupiter.api.Assertions.*;

class FurnaceTest {
    private static Furnace fired(Furnace.Kind kind, Feed feed, Float purity) {
        Furnace furnace = new Furnace(kind);
        assertTrue(furnace.load(feed, purity));
        assertTrue(furnace.fire());
        return furnace;
    }

    /** Ticks until the batch completes and returns how many ticks it took. */
    private static int runToCompletion(Furnace furnace) {
        for (int ticks = 1; ticks <= 1000; ticks++) {
            if (furnace.tick()) return ticks;
        }
        throw new AssertionError("never completed");
    }

    @Test
    void kindsDifferInDurationFeedAndFuel() {
        assertEquals(200, ROASTER.duration());
        assertEquals(320, BLOOMERY.duration());
        assertTrue(ROASTER.burnsCoal());
        assertFalse(BLOOMERY.burnsCoal());
        for (Feed feed : Feed.values()) {
            assertTrue(BLOOMERY.accepts(feed), feed.name());
            assertEquals(feed == Feed.CHALCOPYRITE, ROASTER.accepts(feed), feed.name());
        }
    }

    @Nested
    class Loading {
        @Test
        void acceptsOneChargeWhenIdle() {
            Furnace furnace = new Furnace(BLOOMERY);
            assertTrue(furnace.isIdle());
            assertTrue(furnace.load(Feed.MALACHITE, null));
            assertEquals(Feed.MALACHITE, furnace.charge());
            assertFalse(furnace.load(Feed.NATIVE_COPPER, null), "second charge");
        }

        @Test
        void rejectsMissingOrUnsuitableFeed() {
            assertFalse(new Furnace(BLOOMERY).load(null, null));
            assertFalse(new Furnace(ROASTER).load(Feed.MALACHITE, null));
        }

        @Test
        void rejectsWhileFiringOrHoldingOutput() {
            Furnace furnace = fired(BLOOMERY, Feed.MALACHITE, null);
            assertFalse(furnace.load(Feed.MALACHITE, null), "firing");
            runToCompletion(furnace);
            assertFalse(furnace.load(Feed.MALACHITE, null), "output waiting");
        }

        @Test
        void unloadReturnsChargeOnlyWhenNotFiring() {
            Furnace furnace = new Furnace(BLOOMERY);
            assertNull(furnace.unload());
            furnace.load(Feed.NATIVE_COPPER, 0.5F);
            assertEquals(Feed.NATIVE_COPPER, furnace.unload());
            assertNull(furnace.charge());

            Furnace firing = fired(BLOOMERY, Feed.MALACHITE, null);
            assertNull(firing.unload());
            assertEquals(Feed.MALACHITE, firing.charge());
        }
    }

    @Nested
    class Firing {
        @Test
        void needsACharge() {
            assertFalse(new Furnace(BLOOMERY).fire());
        }

        @Test
        void startsTheFullDuration() {
            Furnace furnace = fired(ROASTER, Feed.CHALCOPYRITE, null);
            assertEquals(200, furnace.remainingTicks());
            assertTrue(furnace.isFiring());
            assertFalse(furnace.isIdle());
            assertFalse(furnace.fire(), "already firing");
        }

        @Test
        void cannotRefireAfterCompletion() {
            Furnace furnace = fired(BLOOMERY, Feed.MALACHITE, null);
            runToCompletion(furnace);
            assertFalse(furnace.fire());
        }

        @Test
        void tickDoesNothingWhenNotFiring() {
            Furnace furnace = new Furnace(BLOOMERY);
            furnace.load(Feed.MALACHITE, null);
            assertFalse(furnace.tick());
            assertEquals(0, furnace.remainingTicks());
        }

        @Test
        void bloomTakes320TicksWithoutBellows() {
            Furnace furnace = fired(BLOOMERY, Feed.MALACHITE, null);
            assertEquals(320, runToCompletion(furnace));
            assertNull(furnace.charge());
            assertEquals(new Product(Product.Kind.COPPER_BLOOM, 0.55F), furnace.output());
            assertFalse(furnace.isFiring());
        }

        @Test
        void roastTakes200Ticks() {
            assertEquals(200, runToCompletion(fired(ROASTER, Feed.CHALCOPYRITE, null)));
        }

        @Test
        void progressCountsUp() {
            Furnace furnace = fired(BLOOMERY, Feed.MALACHITE, null);
            assertEquals(0, furnace.progressPercent());
            for (int i = 0; i < 160; i++) furnace.tick();
            assertEquals(50, furnace.progressPercent());
        }

        @Test
        void takeOutputEmptiesTheFurnace() {
            Furnace furnace = fired(BLOOMERY, Feed.NATIVE_COPPER, null);
            runToCompletion(furnace);
            assertEquals(new Product(Product.Kind.COPPER_BLOOM, 0.98F), furnace.takeOutput());
            assertNull(furnace.output());
            assertTrue(furnace.isIdle());
        }
    }

    @Nested
    class Bellows {
        @Test
        void doublesWorkForFiftyTicks() {
            Furnace furnace = fired(BLOOMERY, Feed.MALACHITE, null);
            assertTrue(furnace.bellows());
            assertEquals(50, furnace.draftTicks());
            furnace.tick();
            assertEquals(318, furnace.remainingTicks());
            assertEquals(49, furnace.draftTicks());
            // 50 doubled ticks do 100 work; the remaining 220 go at single speed.
            assertEquals(49 + 220, runToCompletion(furnace));
        }

        @Test
        void ignoredWhileDraftRunsOrWhenNotFiring() {
            assertFalse(new Furnace(BLOOMERY).bellows(), "not firing");
            Furnace furnace = fired(BLOOMERY, Feed.MALACHITE, null);
            assertTrue(furnace.bellows());
            furnace.tick();
            assertFalse(furnace.bellows(), "draft already running");
            assertEquals(49, furnace.draftTicks());
        }

        @Test
        void roasterHasNoBellows() {
            Furnace furnace = fired(ROASTER, Feed.CHALCOPYRITE, null);
            assertFalse(furnace.bellows());
            assertEquals(0, furnace.draftTicks());
        }

        @Test
        void doubledTickNeverOvershootsZero() {
            Furnace furnace = new Furnace(BLOOMERY);
            furnace.restore(Feed.MALACHITE, null, null, 1, 10);
            assertTrue(furnace.tick());
            assertEquals(0, furnace.remainingTicks());
            assertEquals(0, furnace.draftTicks(), "draft resets on completion");
        }

        @Test
        void restoredDraftInRoasterRunsDownWithoutDoubling() {
            Furnace furnace = new Furnace(ROASTER);
            furnace.restore(Feed.CHALCOPYRITE, null, null, 100, 10);
            furnace.tick();
            assertEquals(99, furnace.remainingTicks());
            assertEquals(9, furnace.draftTicks());
        }
    }

    @Nested
    class Purity {
        @Test
        void nominalPurityPerFeed() {
            assertEquals(0.55F, Feed.MALACHITE.nominalPurity());
            assertEquals(0.98F, Feed.NATIVE_COPPER.nominalPurity());
            assertEquals(0.88F, Feed.ROASTED_COPPER_DUST.nominalPurity());
            assertEquals(0.88F, Feed.CHALCOPYRITE.nominalPurity());
        }

        @ParameterizedTest
        @EnumSource(value = Feed.class, names = {"MALACHITE", "NATIVE_COPPER", "ROASTED_COPPER_DUST"})
        void bloomUsesNominalPurityWhenUnmeasured(Feed feed) {
            assertEquals(new Product(Product.Kind.COPPER_BLOOM, feed.nominalPurity()),
                    Furnace.result(BLOOMERY, feed, null));
        }

        @Test
        void bloomPrefersMeasuredPurity() {
            assertEquals(0.71F, Furnace.result(BLOOMERY, Feed.MALACHITE, 0.71F).purity());
        }

        @Test
        void directChalcopyriteLosesPurity() {
            assertEquals(0.88F - 0.15F, Furnace.result(BLOOMERY, Feed.CHALCOPYRITE, null).purity());
            assertEquals(0.6F - 0.15F, Furnace.result(BLOOMERY, Feed.CHALCOPYRITE, 0.6F).purity());
        }

        @Test
        void directChalcopyriteLossClampsAtZero() {
            assertEquals(0.0F, Furnace.result(BLOOMERY, Feed.CHALCOPYRITE, 0.1F).purity());
        }

        @Test
        void roasterPassesPurityThrough() {
            assertEquals(new Product(Product.Kind.ROASTED_COPPER_DUST, 0.42F),
                    Furnace.result(ROASTER, Feed.CHALCOPYRITE, 0.42F));
            assertEquals(new Product(Product.Kind.ROASTED_COPPER_DUST, null),
                    Furnace.result(ROASTER, Feed.CHALCOPYRITE, null));
        }

        @Test
        void measuredPurityTravelsThroughTheRun() {
            Furnace furnace = fired(ROASTER, Feed.CHALCOPYRITE, 0.93F);
            runToCompletion(furnace);
            assertEquals(0.93F, furnace.output().purity());
        }
    }

    @Nested
    class Restore {
        @Test
        void keepsAValidMidRunState() {
            Furnace furnace = new Furnace(BLOOMERY);
            furnace.restore(Feed.MALACHITE, 0.6F, null, 120, 30);
            assertEquals(120, furnace.remainingTicks());
            assertEquals(30, furnace.draftTicks());
            runToCompletion(furnace);
            assertEquals(0.6F, furnace.output().purity());
        }

        @Test
        void clampsTimersToTheirLimits() {
            Furnace furnace = new Furnace(ROASTER);
            furnace.restore(Feed.CHALCOPYRITE, null, null, 9999, 9999);
            assertEquals(200, furnace.remainingTicks());
            assertEquals(50, furnace.draftTicks());
            furnace.restore(Feed.CHALCOPYRITE, null, null, -5, -5);
            assertEquals(0, furnace.remainingTicks());
            assertEquals(0, furnace.draftTicks());
        }

        @Test
        void dropsTimersWithoutAChargeOrWithOutput() {
            Furnace empty = new Furnace(BLOOMERY);
            empty.restore(null, 0.5F, null, 100, 20);
            assertEquals(0, empty.remainingTicks());
            assertEquals(0, empty.draftTicks());
            assertTrue(empty.isIdle());

            Furnace done = new Furnace(BLOOMERY);
            Product bloom = new Product(Product.Kind.COPPER_BLOOM, 0.55F);
            done.restore(Feed.MALACHITE, null, bloom, 100, 20);
            assertEquals(0, done.remainingTicks());
            assertEquals(0, done.draftTicks());
            assertEquals(bloom, done.output());
        }

        @Test
        void dropsDraftWhenNotFiring() {
            Furnace furnace = new Furnace(BLOOMERY);
            furnace.restore(Feed.MALACHITE, null, null, 0, 20);
            assertEquals(0, furnace.draftTicks());
        }
    }
}
