package de.mini4k.bruecke;

import java.io.BufferedReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

public class DictionaryTest {
    public static void main(String[] args) throws Exception {
        Path path = Paths.get("app/assets/sprachen.txt");
        for (int n = 1; n < Woerter.KURZ.length; n++) {
            try (BufferedReader input = Files.newBufferedReader(path)) {
                Woerter dictionary = new Woerter(input, n);
                boolean enabled = false;
                int count = 0;
                for (String row : Files.readAllLines(path)) {
                    if (row.startsWith("//")) {
                        enabled = row.equals("// Project Icarus");
                    } else if (enabled && !row.isEmpty()) {
                        String[] fields = row.split("\\|", -1);
                        assert !fields[n].isEmpty();
                        assert fields[n].equals(dictionary.t(fields[0])) : row;
                        count++;
                    }
                }
                assert count >= 9;
            }
        }
    }
}
