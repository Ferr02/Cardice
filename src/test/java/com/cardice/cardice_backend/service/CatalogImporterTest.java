package com.cardice.cardice_backend.service;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;

import org.junit.jupiter.api.Test;

class CatalogImporterTest {

    @Test
    void splitsQuotedFieldsWithCommasAndEscapedQuotes() {
        List<String> fields = CatalogImporter.split("1,\"Hello, \"\"World\"\"\",2001,,");
        assertEquals(List.of("1", "Hello, \"World\"", "2001", "", ""), fields);
    }

    @Test
    void convertsARankedGame() {
        List<String> fields = CatalogImporter.split("224517,\"Brass: Birmingham\",2018,1,8.38,8.55,61369,0,,,,,,1,,");
        assertArrayEquals(new Object[] {224517, "Brass: Birmingham", 2018, 1, 8.55, 61369, false},
                CatalogImporter.toRow(fields));
    }

    @Test
    void unrankedGamesAndMissingYearsBecomeNull() {
        Object[] row = CatalogImporter.toRow(CatalogImporter.split("5,Foo,0,0,0,0,10,1,,,,,,,,"));
        assertNull(row[2]);
        assertNull(row[3]);
        assertNull(row[4]);
        assertEquals(true, row[6]);
    }

    @Test
    void skipsRowsWithoutIdOrName() {
        assertNull(CatalogImporter.toRow(CatalogImporter.split(",Foo,2000,1,1,1,1,0")));
        assertNull(CatalogImporter.toRow(CatalogImporter.split("7,,2000,1,1,1,1,0")));
    }
}
