package xanthian.dimensional_traders.config;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Item/amount fields, with optional villager XP and stock fields. */
public final class TradeCsv {
    public record Row(String input, int inputAmount, String output, int outputAmount, int xp, int stock) {
        public Row(String input, int inputAmount, String output, int outputAmount) {
            this(input, inputAmount, output, outputAmount, -1, -1);
        }
        public Row(String input, int inputAmount, String output, int outputAmount, int xp) {
            this(input, inputAmount, output, outputAmount, xp, -1);
        }
        public int xpOrDefault(int defaultXp) { return xp < 0 ? defaultXp : xp; }
        public int stockOrDefault(int defaultStock) { return stock < 0 ? defaultStock : stock; }
    }
    private TradeCsv() {}

    public static List<Row> parse(Reader source, Consumer<String> errors) throws IOException {
        var result = new ArrayList<Row>();
        var reader = new BufferedReader(source);
        boolean header = false;
        boolean malformed = false;
        int columns = 4;
        String line;
        int number = 0;
        while ((line = reader.readLine()) != null) {
            number++;
            if (number == 1) line = line.replace("\uFEFF", "");
            line = line.trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            String[] fields = line.split(",", -1);
            for (int i = 0; i < fields.length; i++) fields[i] = fields[i].trim();
            if (!header) {
                if (List.of(fields).equals(List.of("input", "amount", "output", "amount", "xp", "stock"))) {
                    columns = 6;
                } else if (List.of(fields).equals(List.of("input", "amount", "output", "amount", "xp"))) {
                    columns = 5;
                } else if (!List.of(fields).equals(List.of("input", "amount", "output", "amount"))) {
                    throw new IOException("Expected header input,amount,output,amount[,xp[,stock]] at line " + number);
                }
                header = true;
                continue;
            }
            try {
                if (fields.length != columns) throw new IllegalArgumentException("Expected " + columns + " columns");
                if (!fields[0].matches("[a-z0-9_.-]+:[a-z0-9/._-]+") || !fields[2].matches("[a-z0-9_.-]+:[a-z0-9/._-]+")) {
                    throw new IllegalArgumentException("Use namespaced item IDs, for example minecraft:emerald");
                }
                int input = Integer.parseInt(fields[1]);
                int output = Integer.parseInt(fields[3]);
                if (input < 1 || input > 99 || output < 1 || output > 99) throw new IllegalArgumentException("Amounts must be between 1 and 99");
                int xp = -1;
                if (columns >= 5 && !fields[4].isEmpty()) {
                    xp = Integer.parseInt(fields[4]);
                    if (xp < 0 || xp > 250) throw new IllegalArgumentException("Villager XP must be between 0 and 250, or blank for the level default");
                }
                int stock = -1;
                if (columns == 6 && !fields[5].isEmpty()) {
                    stock = Integer.parseInt(fields[5]);
                    if (stock < 1 || stock > 1024) throw new IllegalArgumentException("Stock must be between 1 and 1024, or blank for the level default");
                }
                result.add(new Row(fields[0], input, fields[2], output, xp, stock));
            } catch (IllegalArgumentException e) {
                errors.accept("line " + number + ": " + e.getMessage());
                malformed = true;
            }
        }
        if (!header) throw new IOException("Missing CSV header");
        if (malformed) throw new IOException("Invalid trade rows; ignoring the entire CSV");
        return List.copyOf(result);
    }
}
