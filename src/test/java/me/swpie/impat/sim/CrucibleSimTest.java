package me.swpie.impat.sim;

import me.swpie.impat.sim.CrucibleSim.Atmosphere;
import me.swpie.impat.sim.CrucibleSim.Draft;
import me.swpie.impat.sim.CrucibleSim.Failure;
import me.swpie.impat.sim.CrucibleSim.Lining;
import me.swpie.impat.sim.CrucibleSim.Metal;
import me.swpie.impat.sim.CrucibleSim.Outcome;
import me.swpie.impat.sim.CrucibleSim.OutputKind;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CrucibleSimTest {
    @Nested
    class TemperatureAndLining {
        @Test
        void startsAtAmbientAndHeatsAndCoolsWithFuel() {
            CrucibleSim sim = new CrucibleSim(Lining.CLAY);
            assertEquals(CrucibleSim.AMBIENT_TEMP, sim.temperature());
            assertFalse(sim.isBurning());

            assertFalse(sim.addFuel(0));
            assertFalse(sim.addFuel(-10));
            assertTrue(sim.addFuel(300));
            assertTrue(sim.isBurning());

            for (int i = 0; i < 300; i++) {
                assertNull(sim.tick());
            }
            assertEquals(CrucibleSim.NORMAL_TARGET_TEMP, sim.temperature());
            assertFalse(sim.isBurning());
            assertFalse(sim.isLiningCracked());

            // Cools back down to ambient once fuel is spent.
            for (int i = 0; i < 500; i++) {
                assertNull(sim.tick());
            }
            assertEquals(CrucibleSim.AMBIENT_TEMP, sim.temperature());
        }

        @Test
        void clayLiningCracksAbove1150C() {
            CrucibleSim sim = new CrucibleSim(Lining.CLAY);
            sim.setDraft(Draft.BELLOWS); // target 1250°C > 1150°C
            sim.addFuel(400);

            Outcome crackEvent = null;
            int crackTick = -1;
            for (int tick = 1; tick <= 400; tick++) {
                Outcome outcome = sim.tick();
                if (outcome != null) {
                    assertNull(crackEvent, "lining crack should only emit once");
                    crackEvent = outcome;
                    crackTick = tick;
                }
            }

            assertNotNull(crackEvent, "clay lining should crack above 1150°C");
            assertTrue(crackEvent.isFailure());
            assertEquals(Failure.LINING_CRACKED, crackEvent.failure());
            assertTrue(crackTick > 0);
            assertTrue(sim.isLiningCracked());
            assertEquals(CrucibleSim.LINING_STRESS_LIMIT, sim.liningStress());
            assertEquals(CrucibleSim.BELLOWS_TARGET_TEMP, sim.temperature());
        }

        @Test
        void firebrickLiningSurvivesBlastAt1550C() {
            CrucibleSim sim = new CrucibleSim(Lining.FIREBRICK);
            sim.setDraft(Draft.BLAST); // target 1550°C <= 1600°C
            sim.addFuel(500);

            for (int i = 0; i < 500; i++) {
                assertNull(sim.tick(), "firebrick should never crack at 1550°C");
            }
            assertEquals(CrucibleSim.BLAST_TARGET_TEMP, sim.temperature());
            assertFalse(sim.isLiningCracked());
            assertEquals(0, sim.liningStress());
        }

        @Test
        void briefOvershootRecoversWhenCooledBelowMaxTemp() {
            CrucibleSim sim = new CrucibleSim(Lining.CLAY);
            sim.restore(Lining.CLAY, Atmosphere.REDUCING, Draft.BELLOWS, false, 1160, 5, 0, false);

            for (int i = 0; i < 5; i++) {
                assertNull(sim.tick());
            }
            assertEquals(5, sim.liningStress());
            assertFalse(sim.isLiningCracked());

            // Fuel is now exhausted; crucible cools below 1150°C and stress recovers.
            for (int i = 0; i < 30; i++) {
                assertNull(sim.tick());
            }
            assertTrue(sim.temperature() <= Lining.CLAY.maxTemp());
            assertEquals(0, sim.liningStress());
            assertFalse(sim.isLiningCracked());
        }

        @Test
        void replaceLiningClearsCrackAndStress() {
            CrucibleSim sim = new CrucibleSim(Lining.CLAY);
            sim.restore(Lining.CLAY, Atmosphere.REDUCING, Draft.BELLOWS, false, 1200, 0, 20, true);
            assertTrue(sim.isLiningCracked());

            sim.replaceLining(Lining.FIREBRICK);
            assertEquals(Lining.FIREBRICK, sim.lining());
            assertFalse(sim.isLiningCracked());
            assertEquals(0, sim.liningStress());
        }
    }

    @Nested
    class BronzeAlloying {
        @Test
        void alloysThreeCopperAndOneTinIntoFourBronzeInReducingAtmosphere() {
            CrucibleSim sim = new CrucibleSim(Lining.CLAY);
            sim.restore(Lining.CLAY, Atmosphere.REDUCING, Draft.BELLOWS, false, 1100, 100, 0, false);

            Outcome outcome = sim.alloyBronze(0.80F, 0.90F, 1.00F);
            assertTrue(outcome.isSuccess());
            assertEquals(OutputKind.BRONZE, outcome.product());
            assertEquals(4, outcome.count());
            assertEquals(0.90F, outcome.purity(), 1e-6F);
            assertNull(outcome.failure());
        }

        @Test
        void rejectsBronzeWhenLiningIsCracked() {
            CrucibleSim sim = new CrucibleSim(Lining.CLAY);
            sim.restore(Lining.CLAY, Atmosphere.REDUCING, Draft.BELLOWS, false, 1100, 100, 20, true);

            Outcome outcome = sim.alloyBronze(0.85F, 0.85F, 0.85F);
            assertTrue(outcome.isFailure());
            assertEquals(Failure.LINING_CRACKED, outcome.failure());
        }

        @Test
        void rejectsBronzeInOxidizingAtmosphereOrBelowCopperMeltingPoint() {
            CrucibleSim sim = new CrucibleSim(Lining.CLAY);
            sim.restore(Lining.CLAY, Atmosphere.OXIDIZING, Draft.BELLOWS, false, 1100, 100, 0, false);
            assertEquals(Failure.WRONG_ATMOSPHERE, sim.alloyBronze(0.90F, 0.90F, 0.90F).failure());

            sim.setAtmosphere(Atmosphere.REDUCING);
            sim.restore(Lining.CLAY, Atmosphere.REDUCING, Draft.NORMAL, false, 1050, 100, 0, false);
            assertEquals(Failure.INSUFFICIENT_TEMPERATURE, sim.alloyBronze(0.90F, 0.90F, 0.90F).failure());
        }

        @Test
        void rejectsInvalidBronzeRatio() {
            CrucibleSim sim = new CrucibleSim(Lining.CLAY);
            sim.restore(Lining.CLAY, Atmosphere.REDUCING, Draft.BELLOWS, false, 1100, 100, 0, false);

            Outcome outcome = sim.alloyBronze(2, 1, 0.90F, 0.90F);
            assertTrue(outcome.isFailure());
            assertEquals(Failure.INVALID_RECIPE, outcome.failure());
        }
    }

    @Nested
    class ZincVolatilityAndBrass {
        @Test
        void unsealedZincVaporizesAtOrAbove907C() {
            CrucibleSim sim = new CrucibleSim(Lining.CLAY);
            sim.restore(Lining.CLAY, Atmosphere.REDUCING, Draft.NORMAL, false, 907, 100, 0, false);

            Outcome meltOutcome = sim.meltMetal(Metal.ZINC, 1, 1.0F);
            assertTrue(meltOutcome.isFailure());
            assertEquals(Failure.ZINC_VAPORIZED, meltOutcome.failure());

            // Unsealed brass attempt at copper melting point also vaporizes zinc.
            sim.restore(Lining.CLAY, Atmosphere.REDUCING, Draft.BELLOWS, false, 1100, 100, 0, false);
            Outcome brassOutcome = sim.alloyBrass(0.90F, 0.90F, 0.90F);
            assertTrue(brassOutcome.isFailure());
            assertEquals(Failure.ZINC_VAPORIZED, brassOutcome.failure());
        }

        @Test
        void unsealedZincMeltsSafelyBelowBoilingPoint() {
            CrucibleSim sim = new CrucibleSim(Lining.CLAY);
            sim.restore(Lining.CLAY, Atmosphere.REDUCING, Draft.NORMAL, false, 500, 100, 0, false);

            Outcome outcome = sim.meltMetal(Metal.ZINC, 2, 1.0F, 1.0F);
            assertTrue(outcome.isSuccess());
            assertEquals(OutputKind.ZINC, outcome.product());
            assertEquals(2, outcome.count());
        }

        @Test
        void sealedCementationBrassSucceedsAtOrAbove1085C() {
            CrucibleSim sim = new CrucibleSim(Lining.CLAY);
            sim.restore(Lining.CLAY, Atmosphere.REDUCING, Draft.BELLOWS, true, 1085, 100, 0, false);

            Outcome outcome = sim.alloyBrass(0.75F, 0.85F, 0.95F);
            assertTrue(outcome.isSuccess());
            assertEquals(OutputKind.BRASS, outcome.product());
            assertEquals(4, outcome.count());
            assertEquals(0.85F, outcome.purity(), 1e-6F);
            assertNull(outcome.failure());
        }

        @Test
        void sealedBrassStillRequiresReducingAtmosphereAndCopperMeltingPoint() {
            CrucibleSim sim = new CrucibleSim(Lining.CLAY);
            sim.restore(Lining.CLAY, Atmosphere.OXIDIZING, Draft.BELLOWS, true, 1100, 100, 0, false);
            assertEquals(Failure.WRONG_ATMOSPHERE, sim.alloyBrass(0.90F, 0.90F, 0.90F).failure());

            sim.restore(Lining.CLAY, Atmosphere.REDUCING, Draft.NORMAL, true, 1000, 100, 0, false);
            assertEquals(Failure.INSUFFICIENT_TEMPERATURE, sim.alloyBrass(0.90F, 0.90F, 0.90F).failure());
        }
    }

    @Nested
    class CopperPurityBlending {
        @Test
        void computesMassWeightedAverageWithoutEverRoundingUpward() {
            // Exact binary-repeating fraction 2/3 = 0.666666666...
            float blendedTwoThirds = CrucibleSim.blendPurity(0.0F, 1.0F, 1.0F);
            assertTrue(blendedTwoThirds <= 2.0 / 3.0,
                    "blended purity " + blendedTwoThirds + " must not round upward above 2/3");
            assertEquals(0.6666666F, blendedTwoThirds);

            // Mixing low-grade malachite copper (0.55) with native copper (0.98) never grants free purity.
            float[] inputs = {0.55F, 0.55F, 0.98F};
            double exactMean = ((double) 0.55F + (double) 0.55F + (double) 0.98F) / 3.0;
            float blended = CrucibleSim.blendPurity(inputs);
            assertTrue(blended <= exactMean,
                    "blended purity " + blended + " must not exceed exact mean " + exactMean);
            assertEquals((float) exactMean, blended, 1e-6F);
        }

        @Test
        void equalPuritiesArePreservedExactly() {
            assertEquals(0.85F, CrucibleSim.blendPurity(0.85F, 0.85F, 0.85F));
            assertEquals(1.0F, CrucibleSim.blendPurity(1.0F, 1.0F));
            assertEquals(0.0F, CrucibleSim.blendPurity(0.0F, 0.0F));
        }

        @Test
        void meltCopperProducesBlendedPurityForNInputs() {
            CrucibleSim sim = new CrucibleSim(Lining.CLAY);
            sim.restore(Lining.CLAY, Atmosphere.REDUCING, Draft.BELLOWS, false, 1100, 100, 0, false);

            Outcome outcome = sim.meltCopper(0.50F, 0.60F, 0.70F, 0.80F);
            assertTrue(outcome.isSuccess());
            assertEquals(OutputKind.COPPER, outcome.product());
            assertEquals(4, outcome.count());
            assertTrue(outcome.purity() <= 0.65);
            assertEquals(0.65F, outcome.purity(), 1e-6F);
        }

        @Test
        void ironRequiresFirebrickBlastTemperature() {
            CrucibleSim sim = new CrucibleSim(Lining.FIREBRICK);
            sim.restore(Lining.FIREBRICK, Atmosphere.REDUCING, Draft.BLAST, false, 1537, 100, 0, false);
            assertEquals(Failure.INSUFFICIENT_TEMPERATURE, sim.meltMetal(Metal.IRON, 1, 1.0F).failure());

            sim.restore(Lining.FIREBRICK, Atmosphere.REDUCING, Draft.BLAST, false, 1538, 100, 0, false);
            Outcome outcome = sim.meltMetal(Metal.IRON, 1, 1.0F);
            assertTrue(outcome.isSuccess());
            assertEquals(OutputKind.IRON, outcome.product());
            assertEquals(1, outcome.count());
        }
    }

    @Nested
    class SulfurVulcanization {
        @Test
        void curesRawLatexAndSulfurBetween150CAnd300C() {
            CrucibleSim sim = new CrucibleSim(Lining.CLAY);

            for (int temp : new int[]{150, 225, 300}) {
                sim.restore(Lining.CLAY, Atmosphere.OXIDIZING, Draft.NORMAL, false, temp, 100, 0, false);
                Outcome outcome = sim.vulcanizeRubber(2, 2);
                assertTrue(outcome.isSuccess(), "should cure at " + temp + "°C");
                assertEquals(OutputKind.CURED_RUBBER, outcome.product());
                assertEquals(2, outcome.count());
            }
        }

        @Test
        void charsRubberAbove350C() {
            CrucibleSim sim = new CrucibleSim(Lining.CLAY);
            sim.restore(Lining.CLAY, Atmosphere.OXIDIZING, Draft.NORMAL, false, 351, 100, 0, false);

            Outcome outcome = sim.vulcanizeRubber(1, 1);
            assertTrue(outcome.isFailure());
            assertEquals(Failure.RUBBER_CHARRED, outcome.failure());

            sim.restore(Lining.CLAY, Atmosphere.OXIDIZING, Draft.NORMAL, false, 500, 100, 0, false);
            assertEquals(Failure.RUBBER_CHARRED, sim.vulcanizeRubber(1, 1).failure());
        }

        @Test
        void rejectsVulcanizationWhenTooColdOrOutOfWindowOrWrongAtmosphere() {
            CrucibleSim sim = new CrucibleSim(Lining.CLAY);

            sim.restore(Lining.CLAY, Atmosphere.OXIDIZING, Draft.NORMAL, false, 149, 100, 0, false);
            assertEquals(Failure.INSUFFICIENT_TEMPERATURE, sim.vulcanizeRubber(1, 1).failure());

            sim.restore(Lining.CLAY, Atmosphere.OXIDIZING, Draft.NORMAL, false, 325, 100, 0, false);
            assertEquals(Failure.TEMPERATURE_OUT_OF_RANGE, sim.vulcanizeRubber(1, 1).failure());

            sim.restore(Lining.CLAY, Atmosphere.REDUCING, Draft.NORMAL, false, 225, 100, 0, false);
            assertEquals(Failure.WRONG_ATMOSPHERE, sim.vulcanizeRubber(1, 1).failure());

            sim.restore(Lining.CLAY, Atmosphere.OXIDIZING, Draft.NORMAL, false, 225, 100, 0, false);
            assertEquals(Failure.INVALID_RECIPE, sim.vulcanizeRubber(2, 1).failure());
        }
    }

    @Nested
    class Restore {
        @Test
        void preservesValidSavedState() {
            CrucibleSim sim = new CrucibleSim();
            sim.restore(Lining.FIREBRICK, Atmosphere.REDUCING, Draft.BLAST, true, 1420, 75, 4, false);

            assertEquals(Lining.FIREBRICK, sim.lining());
            assertEquals(Atmosphere.REDUCING, sim.atmosphere());
            assertEquals(Draft.BLAST, sim.draft());
            assertTrue(sim.isSealed());
            assertEquals(1420, sim.temperature());
            assertEquals(75, sim.fuelTicks());
            assertEquals(4, sim.liningStress());
            assertFalse(sim.isLiningCracked());
        }

        @Test
        void clampsOutOfBoundsValuesAndHandlesNulls() {
            CrucibleSim sim = new CrucibleSim();
            sim.restore(null, null, null, false, -50, -20, 999, false);

            assertEquals(Lining.CLAY, sim.lining());
            assertEquals(Atmosphere.OXIDIZING, sim.atmosphere());
            assertEquals(Draft.NORMAL, sim.draft());
            assertEquals(CrucibleSim.AMBIENT_TEMP, sim.temperature());
            assertEquals(0, sim.fuelTicks());
            assertEquals(CrucibleSim.LINING_STRESS_LIMIT - 1, sim.liningStress());
            assertFalse(sim.isLiningCracked());

            sim.restore(Lining.FIREBRICK, Atmosphere.REDUCING, Draft.BLAST, true, 9999, 10, -5, true);
            assertEquals(CrucibleSim.MAX_TEMP, sim.temperature());
            assertEquals(CrucibleSim.LINING_STRESS_LIMIT, sim.liningStress());
            assertTrue(sim.isLiningCracked());
        }
    }
}
