package com.ks.android.minecrft.launcher;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.EOFException;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;
import java.util.zip.ZipInputStream;

/**
 * Extracts runtime libraries appended to the end of the bundled libgxcore.so.
 *
 * Derived from LeviLauncher-Android's GxCoreLibraryBundle (Apache-2.0).
 */
final class GxCoreLibraryBundle {
    private static final int END_HEADER_SIZE = 22;
    private static final int END_SIGNATURE = 0x06054b50;
    private static final int CENTRAL_HEADER_SIZE = 46;
    private static final int CENTRAL_SIGNATURE = 0x02014b50;
    private static final int LOCAL_HEADER_SIZE = 30;

    private GxCoreLibraryBundle() {
    }

    static void extract(File bundle, String fileName, File output) throws IOException {
        String entryName = "lib/" + fileName;
        try (FileInputStream input = new FileInputStream(bundle)) {
            FileChannel channel = input.getChannel();
            channel.position(findEntryOffset(channel, entryName));
            try (ZipInputStream zip = new ZipInputStream(
                    new BufferedInputStream(input, 256 * 1024))) {
                ZipEntry entry = zip.getNextEntry();
                if (entry == null || !entryName.equals(entry.getName()) || entry.getSize() <= 0) {
                    throw new ZipException("Invalid " + fileName + " entry in libgxcore.so");
                }
                long copied = 0;
                try (OutputStream out = new BufferedOutputStream(
                        new FileOutputStream(output), 256 * 1024)) {
                    byte[] buffer = new byte[256 * 1024];
                    int count;
                    while ((count = zip.read(buffer)) != -1) {
                        out.write(buffer, 0, count);
                        copied += count;
                    }
                }
                if (copied != entry.getSize()) {
                    throw new ZipException("Incomplete " + fileName + " entry in libgxcore.so");
                }
            }
        }
    }

    private static long findEntryOffset(FileChannel channel, String name) throws IOException {
        long endOffset = channel.size() - END_HEADER_SIZE;
        if (endOffset < 0) {
            throw new ZipException("Missing runtime bundle in libgxcore.so");
        }
        ByteBuffer end = readAt(channel, endOffset, END_HEADER_SIZE);
        if (end.getInt(0) != END_SIGNATURE || unsignedShort(end, 20) != 0) {
            throw new ZipException("Missing runtime bundle in libgxcore.so");
        }
        long directoryStart = unsignedInt(end, 16);
        long directorySize = unsignedInt(end, 12);
        if (directoryStart + directorySize != endOffset) {
            throw new ZipException("Invalid runtime bundle directory in libgxcore.so");
        }

        byte[] expectedName = name.getBytes(StandardCharsets.UTF_8);
        long offset = directoryStart;
        while (offset < endOffset) {
            if (endOffset - offset < CENTRAL_HEADER_SIZE) {
                throw new ZipException("Incomplete runtime bundle directory in libgxcore.so");
            }
            ByteBuffer header = readAt(channel, offset, CENTRAL_HEADER_SIZE);
            if (header.getInt(0) != CENTRAL_SIGNATURE) {
                throw new ZipException("Invalid runtime bundle entry in libgxcore.so");
            }
            int nameLength = unsignedShort(header, 28);
            long nameOffset = offset + CENTRAL_HEADER_SIZE;
            offset = nameOffset + nameLength
                    + unsignedShort(header, 30)
                    + unsignedShort(header, 32);
            if (offset > endOffset) {
                throw new ZipException("Incomplete runtime bundle entry in libgxcore.so");
            }
            if (nameLength == expectedName.length) {
                byte[] actual = new byte[nameLength];
                ByteBuffer nameBuffer = readAt(channel, nameOffset, nameLength);
                nameBuffer.position(0);
                nameBuffer.get(actual);
                if (java.util.Arrays.equals(actual, expectedName)) {
                    long localOffset = unsignedInt(header, 42);
                    if (localOffset + LOCAL_HEADER_SIZE > directoryStart) {
                        throw new ZipException("Invalid offset for " + name + " in libgxcore.so");
                    }
                    return localOffset;
                }
            }
        }
        throw new ZipException(name + " is missing from libgxcore.so");
    }

    private static ByteBuffer readAt(FileChannel channel, long offset, int size)
            throws IOException {
        ByteBuffer buffer = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN);
        channel.position(offset);
        while (buffer.hasRemaining()) {
            if (channel.read(buffer) <= 0) {
                throw new EOFException("Incomplete runtime bundle in libgxcore.so");
            }
        }
        return buffer;
    }

    private static int unsignedShort(ByteBuffer buffer, int offset) {
        return buffer.getShort(offset) & 0xffff;
    }

    private static long unsignedInt(ByteBuffer buffer, int offset) {
        return buffer.getInt(offset) & 0xffffffffL;
    }
}
