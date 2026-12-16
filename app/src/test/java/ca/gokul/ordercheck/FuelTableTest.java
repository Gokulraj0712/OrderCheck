package ca.gokul.ordercheck;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;

public class FuelTableTest {

    private static final float D = 0.001f;

    @Test public void knownCar() {
        assertEquals(8.0f, FuelTable.lookup("Toyota", "Corolla", 2015), D);
    }

    @Test public void ignoresCaseSpacesAndDashes() {
        assertEquals(9.4f, FuelTable.lookup("honda", "crv", 2018), D);
        assertEquals(9.4f, FuelTable.lookup(" HONDA ", "CR-V", 0), D);
    }

    @Test public void hybrid() {
        assertEquals(4.5f, FuelTable.lookup("Toyota", "Corolla Hybrid", 2021), D);
    }

    @Test public void hybridNotListed_fallsBackToRegularCar() {
        assertEquals(7.9f, FuelTable.lookup("Honda", "Civic Hybrid", 2010), D);
    }

    @Test public void yearRanges() {
        assertEquals(12.5f, FuelTable.lookup("Toyota", "Venza", 2012), D);
        assertEquals(5.9f, FuelTable.lookup("Toyota", "Venza", 2022), D);
        assertEquals(0f, FuelTable.lookup("Toyota", "Venza", 2018), D); // not made then
    }

    @Test public void mazdaNumberOnly() {
        assertEquals(8.0f, FuelTable.lookup("Mazda", "3", 2016), D);
    }

    @Test public void cx30_isNotMistakenForCx3() {
        assertEquals(8.6f, FuelTable.lookup("Mazda", "CX-30", 2021), D);
        assertEquals(7.9f, FuelTable.lookup("Mazda", "CX-3", 2019), D);
    }

    @Test public void modelWithTrim_matchesByPrefix() {
        assertEquals(8.0f, FuelTable.lookup("Toyota", "Corolla LE", 2015), D);
    }

    @Test public void unknownOrEmpty_isZero() {
        assertEquals(0f, FuelTable.lookup("Tesla", "Model 3", 2022), D);
        assertEquals(0f, FuelTable.lookup("", "Corolla", 2015), D);
        assertEquals(0f, FuelTable.lookup("Toyota", null, 2015), D);
    }

    @Test public void makesAndModels() {
        List<String> makes = FuelTable.makes();
        assertTrue(makes.contains("Toyota"));
        assertEquals(makes.size(), makes.stream().distinct().count());
        List<String> models = FuelTable.models("toyota");
        assertTrue(models.contains("Corolla"));
        assertTrue(models.contains("Corolla Hybrid"));
        assertEquals("Venza listed once", 1, models.stream().filter("Venza"::equals).count());
        assertTrue(FuelTable.models("Nobody").isEmpty());
    }
}
