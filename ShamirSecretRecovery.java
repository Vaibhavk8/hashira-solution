import java.util.*;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.Paths;

public class ShamirSecretRecovery {

    static class Point {
        long x, y;
        Point(long x, long y) { 
            this.x = x; 
            this.y = y; 
        }
        @Override
        public String toString() {
            return "(" + x + ", " + y + ")";
        }
    }

    // Convert number from any base to decimal
    public static long convertToDecimal(String value, int base) {
        try {
            return Long.parseLong(value, base);
        } catch (NumberFormatException e) {
            java.math.BigInteger big = new java.math.BigInteger(value, base);
            return big.longValue();
        }
    }

    // Lagrange interpolation to find constant term at x
    public static double lagrangeInterpolation(List<Point> points, long x) {
        double result = 0;
        int n = points.size();

        for (int i = 0; i < n; i++) {
            double term = points.get(i).y;
            for (int j = 0; j < n; j++) {
                if (i != j) {
                    term *= (double)(x - points.get(j).x) / (points.get(i).x - points.get(j).x);
                }
            }
            result += term;
        }
        return result;
    }

    // Matrix method to find constant term
    public static long findConstantUsingMatrix(List<Point> points) {
        int n = points.size();
        double[][] matrix = new double[n][n];
        double[] constants = new double[n];

        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                matrix[i][j] = Math.pow(points.get(i).x, j);
            }
            constants[i] = points.get(i).y;
        }

        double[] coefficients = gaussianElimination(matrix, constants);
        return Math.round(coefficients[0]);
    }

    // Gaussian elimination for linear equations
    public static double[] gaussianElimination(double[][] A, double[] b) {
        int n = b.length;

        for (int p = 0; p < n; p++) {
            int max = p;
            for (int i = p + 1; i < n; i++) {
                if (Math.abs(A[i][p]) > Math.abs(A[max][p])) max = i;
            }

            double[] temp = A[p]; A[p] = A[max]; A[max] = temp;
            double t = b[p]; b[p] = b[max]; b[max] = t;

            if (Math.abs(A[p][p]) <= 1e-10) throw new RuntimeException("Matrix is singular");

            for (int i = p + 1; i < n; i++) {
                double alpha = A[i][p] / A[p][p];
                b[i] -= alpha * b[p];
                for (int j = p; j < n; j++) A[i][j] -= alpha * A[p][j];
            }
        }

        double[] x = new double[n];
        for (int i = n - 1; i >= 0; i--) {
            double sum = 0;
            for (int j = i + 1; j < n; j++) sum += A[i][j] * x[j];
            x[i] = (b[i] - sum) / A[i][i];
        }
        return x;
    }

    // Simple JSON parser for this specific structure
    public static Map<String, Object> parseJSON(String jsonContent) {
        Map<String, Object> result = new HashMap<>();
        jsonContent = jsonContent.replaceAll("\\s+", "").replaceAll("^\\{|\\}$", "");
        List<String> parts = new ArrayList<>();
        int braceCount = 0;
        int start = 0;
        for (int i = 0; i < jsonContent.length(); i++) {
            if (jsonContent.charAt(i) == '{') braceCount++;
            if (jsonContent.charAt(i) == '}') braceCount--;
            if (jsonContent.charAt(i) == ',' && braceCount == 0) {
                parts.add(jsonContent.substring(start, i));
                start = i + 1;
            }
        }
        parts.add(jsonContent.substring(start));

        for (String part : parts) {
            if (part.contains("\"keys\"")) {
                String keysContent = part.substring(part.indexOf('{') + 1, part.lastIndexOf('}'));
                Map<String, Integer> keys = new HashMap<>();
                String[] keyPairs = keysContent.split(",");
                for (String keyPair : keyPairs) {
                    String[] kv = keyPair.split(":");
                    String key = kv[0].replaceAll("\"", "");
                    int value = Integer.parseInt(kv[1]);
                    keys.put(key, value);
                }
                result.put("keys", keys);
            } else {
                String[] mainSplit = part.split(":", 2);
                String key = mainSplit[0].replaceAll("\"", "");
                if (mainSplit[1].startsWith("{")) {
                    String objContent = mainSplit[1].substring(1, mainSplit[1].length() - 1);
                    Map<String, String> obj = new HashMap<>();
                    String[] objPairs = objContent.split(",");
                    for (String objPair : objPairs) {
                        String[] kv = objPair.split(":", 2);
                        String objKey = kv[0].replaceAll("\"", "");
                        String objValue = kv[1].replaceAll("\"", "");
                        obj.put(objKey, objValue);
                    }
                    result.put(key, obj);
                }
            }
        }
        return result;
    }

    // Solve secret from a JSON file
    public static void solveFromFile(String filename) {
        try {
            System.out.println("Reading from file: " + filename);
            String jsonContent = new String(Files.readAllBytes(Paths.get(filename)));
            Map<String, Object> data = parseJSON(jsonContent);

            @SuppressWarnings("unchecked")
            Map<String, Integer> keys = (Map<String, Integer>) data.get("keys");
            int n = keys.get("n");
            int k = keys.get("k");

            System.out.println("\n=== ANALYSIS ===");
            System.out.println("n (total roots): " + n);
            System.out.println("k (minimum roots needed): " + k);
            System.out.println("Polynomial degree: " + (k - 1));

            List<Point> points = new ArrayList<>();
            System.out.println("\n=== DECODED POINTS ===");
            for (int i = 1; i <= n; i++) {
                String key = String.valueOf(i);
                if (data.containsKey(key)) {
                    @SuppressWarnings("unchecked")
                    Map<String, String> pointData = (Map<String, String>) data.get(key);
                    int base = Integer.parseInt(pointData.get("base"));
                    String value = pointData.get("value");

                    long x = i;
                    long y = convertToDecimal(value, base);

                    points.add(new Point(x, y));
                    System.out.printf("Point %d: (%d, %d) [base %d: \"%s\"]%n", i, x, y, base, value);
                }
            }

            List<Point> selectedPoints = points.subList(0, k);
            System.out.println("\n=== INTERPOLATION ===");
            System.out.println("Using first " + k + " points:");
            selectedPoints.forEach(System.out::println);

            double secretDouble = lagrangeInterpolation(selectedPoints, 0);
            long secret = Math.round(secretDouble);

            System.out.println("\n=== RESULT ===");
            System.out.println("The constant term (secret): " + secret);
            System.out.println("Raw calculation result: " + secretDouble);

            try {
                long secretMatrix = findConstantUsingMatrix(selectedPoints);
                System.out.println("Matrix method verification: " + secretMatrix);
                if (secret == secretMatrix) System.out.println("✓ Both methods agree!");
                else System.out.println("⚠ Methods disagree - using Lagrange result");
            } catch (Exception e) {
                System.out.println("Matrix method failed (likely due to large numbers): " + e.getMessage());
            }

        } catch (IOException e) {
            System.err.println("Error reading file: " + e.getMessage());
        } catch (Exception e) {
            System.err.println("Error processing JSON: " + e.getMessage());
            e.printStackTrace();
        }
    }

    public static void main(String[] args) {
        System.out.println("Shamir's Secret Sharing - Constant Term Calculator");
        System.out.println("=".repeat(55));

        if (args.length > 0) {
            solveFromFile(args[0]);
        } else {
            System.out.println("No filename provided. Trying default files...\n");
            String[] possibleFiles = { "testcase1.json", "testcase2.json", "test1.json",
                                       "test2.json", "input1.json", "input2.json", "sample.json" };
            boolean foundFile = false;
            for (String filename : possibleFiles) {
                if (new File(filename).exists()) {
                    System.out.println("Found file: " + filename);
                    solveFromFile(filename);
                    foundFile = true;
                    System.out.println("\n" + "=".repeat(55) + "\n");
                }
            }
            if (!foundFile) {
                System.out.println("No JSON files found in current directory.");
                System.out.println("Usage: java ShamirSecretRecovery <filename.json>");
            }
        }
    }
}
