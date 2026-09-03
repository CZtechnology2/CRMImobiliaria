package com.crmimobiliario.shared;

/**
 * Valida CPF (11 dígitos) e CNPJ (14 dígitos) pelo algoritmo de dígito
 * verificador padrão da Receita Federal — não confirma que o documento
 * existe de fato, só que os dígitos são matematicamente consistentes
 * (rejeita erros de digitação e sequências óbvias tipo "111.111.111-11").
 * Aceita o valor formatado ou só os dígitos; ignora qualquer outro
 * caractere antes de validar.
 */
public final class CpfCnpjValidator {

    private CpfCnpjValidator() {
    }

    public static boolean isValid(String value) {
        if (value == null) return false;
        String digits = value.replaceAll("\\D", "");
        return switch (digits.length()) {
            case 11 -> isValidCpf(digits);
            case 14 -> isValidCnpj(digits);
            default -> false;
        };
    }

    private static boolean isValidCpf(String d) {
        if (allSameDigit(d)) return false;
        int check1 = calcCheckDigit(d, 9, new int[]{10, 9, 8, 7, 6, 5, 4, 3, 2});
        if (check1 != Character.getNumericValue(d.charAt(9))) return false;
        int check2 = calcCheckDigit(d, 10, new int[]{11, 10, 9, 8, 7, 6, 5, 4, 3, 2});
        return check2 == Character.getNumericValue(d.charAt(10));
    }

    private static boolean isValidCnpj(String d) {
        if (allSameDigit(d)) return false;
        int check1 = calcCheckDigit(d, 12, new int[]{5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2});
        if (check1 != Character.getNumericValue(d.charAt(12))) return false;
        int check2 = calcCheckDigit(d, 13, new int[]{6, 5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2});
        return check2 == Character.getNumericValue(d.charAt(13));
    }

    private static int calcCheckDigit(String digits, int length, int[] weights) {
        int sum = 0;
        for (int i = 0; i < length; i++) {
            sum += Character.getNumericValue(digits.charAt(i)) * weights[i];
        }
        int remainder = sum % 11;
        return remainder < 2 ? 0 : 11 - remainder;
    }

    private static boolean allSameDigit(String digits) {
        return digits.chars().distinct().count() == 1;
    }
}
