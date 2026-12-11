package minimarketapp;

import java.util.Map;
import java.util.Scanner;

public class PenjualanMember implements Transaksi {
    private static final double DISKON_MEMBER = 0.10;

    private final Map<Barang, Integer> keranjang;
    private final Scanner input;

    public PenjualanMember(Map<Barang, Integer> keranjang, Scanner input) {
        this.keranjang = keranjang;
        this.input = input;
    }

    @Override
    public void prosesTransaksi() {
        System.out.println("=== PENJUALAN MEMBER ===");
        // penjualan dengan diskon 10%
        PenjualanReguler.jualBarang(keranjang, DISKON_MEMBER, "MEMBER", input);
    }
}
