/*
 *    GeoTools - The Open Source Java GIS Toolkit
 *    http://geotools.org
 *
 *    (C) 2014, Open Source Geospatial Foundation (OSGeo)
 *
 *    This library is free software; you can redistribute it and/or
 *    modify it under the terms of the GNU Lesser General Public
 *    License as published by the Free Software Foundation;
 *    version 2.1 of the License.
 *
 *    This library is distributed in the hope that it will be useful,
 *    but WITHOUT ANY WARRANTY; without even the implied warranty of
 *    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 *    Lesser General Public License for more details.
 */
package org.geotools.process.spatialstatistics.storage;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertThrows;

import java.io.File;
import java.io.IOException;
import java.nio.BufferUnderflowException;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;

import org.geotools.data.shapefile.dbf.DbaseFileHeader;
import org.geotools.data.shapefile.dbf.DbaseFileReader;
import org.geotools.data.shapefile.dbf.DbaseFileWriter;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class ShapeFileEditorTest {
    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    private final ShapeFileEditor editor = new ShapeFileEditor(StandardCharsets.UTF_8);

    @Test
    public void removeFieldInPlacePreservesAllRecords() throws IOException {
        File dbf = createTable("points.dbf", 3, 3);
        assertTrue(editor.removeField(dbf, dbf, new String[] { "DROP" }));
        assertRecords(dbf);
    }

    @Test
    public void removeFieldToSeparateFileLeavesSourceUnchanged() throws IOException {
        File source = createTable("source.dbf", 3, 3);
        byte[] original = Files.readAllBytes(source.toPath());
        File dest = new File(folder.getRoot(), "output.dbf");

        assertTrue(editor.removeField(source, dest, new String[] { "DROP" }));
        assertRecords(dest);
        assertArrayEquals(original, Files.readAllBytes(source.toPath()));
    }

    @Test
    public void removeFieldInPlaceDoesNotReplaceOriginalIfReadingFails() throws IOException {
        File dbf = createTable("truncated.dbf", 3, 1);
        byte[] original = Files.readAllBytes(dbf.toPath());

        assertThrows(BufferUnderflowException.class,
                () -> editor.removeField(dbf, dbf, new String[] { "DROP" }));
        assertArrayEquals(original, Files.readAllBytes(dbf.toPath()));
    }

    private File createTable(String name, int declaredRows, int writtenRows) throws IOException {
        File dbf = folder.newFile(name);
        DbaseFileHeader header = new DbaseFileHeader();
        header.addColumn("DROP", 'C', 20, 0);
        header.addColumn("KEEP", 'N', 4, 0);
        header.setNumRecords(declaredRows);

        try (FileChannel channel = FileChannel.open(dbf.toPath(), StandardOpenOption.WRITE);
                DbaseFileWriter writer = new DbaseFileWriter(header, channel,
                        StandardCharsets.UTF_8)) {
            for (int i = 0; i < writtenRows; i++) {
                writer.write(new Object[] { "old", 10 + i });
            }
        }

        return dbf;
    }

    private void assertRecords(File dbf) throws IOException {
        try (FileChannel channel = FileChannel.open(dbf.toPath());
                DbaseFileReader reader = new DbaseFileReader(channel, false,
                        StandardCharsets.UTF_8)) {
            assertEquals(1, reader.getHeader().getNumFields());
            assertEquals("KEEP", reader.getHeader().getFieldName(0));
            assertEquals(3, reader.getHeader().getNumRecords());
            for (int i = 0; i < 3; i++) {
                assertEquals(10 + i, ((Number) reader.readEntry()[0]).intValue());
            }
        }
    }
}
