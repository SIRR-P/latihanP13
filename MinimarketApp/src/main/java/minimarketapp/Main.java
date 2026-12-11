package minimarketapp;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Scanner;

public class Main {
    private static final Scanner input = new Scanner(System.in);

    public static void main(String[] args) {
        String pilihan;
        do {
            System.out.println("\n===== MINIMARKET =====");
            System.out.println("1. Input Data Barang");
            System.out.println("2. Transaksi Penjualan");
            System.out.println("0. Keluar");
            System.out.print("Pilih menu: ");
            pilihan = input.nextLine().trim();

            switch (pilihan) {
                case "1" -> inputBarang();
                case "2" -> transaksiPenjualan();
                case "0" -> System.out.println("Program selesai.");
                default -> System.out.println("Pilihan tidak tersedia.");
            }
        } while (!pilihan.equals("0"));
    }

    private static void inputBarang() {
        System.out.println("\n=== INPUT DATA BARANG ===");
        System.out.print("ID Barang   : ");
        String id = input.nextLine().trim().toUpperCase();
        System.out.print("Nama Barang : ");
        String nama = input.nextLine().trim();
        if (id.isEmpty() || nama.isEmpty()) {
            System.out.println("ID dan nama barang wajib diisi!");
            return;
        }

        double harga;
        int stok;
        try {
            System.out.print("Harga       : ");
            harga = Double.parseDouble(input.nextLine().trim());
            System.out.print("Stok        : ");
            stok = Integer.parseInt(input.nextLine().trim());
        } catch (NumberFormatException e) {
            System.out.println("Harga dan stok harus berupa angka!");
            return;
        }
        if (harga <= 0 || stok < 0) {
            System.out.println("Harga atau stok tidak valid!");
            return;
        }

        Barang barang = new Barang(id, nama, harga, stok);
        String sql = "INSERT INTO barang (id_barang, nama_barang, harga, stok) VALUES (?, ?, ?, ?)";
        try (Connection conn = KoneksiDB.getConnection()) {
            if (conn == null) {
                return;
            }
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, barang.getIdBarang());
                ps.setString(2, barang.getNamaBarang());
                ps.setDouble(3, barang.getHarga());
                ps.setInt(4, barang.getStok());
                ps.executeUpdate();
                System.out.println("Data barang berhasil disimpan!");
            }
        } catch (SQLException e) {
            System.out.println("Gagal menyimpan: " + e.getMessage());
        }
    }

    private static void transaksiPenjualan() {
        System.out.println("\n=== TRANSAKSI PENJUALAN ===");
        System.out.print("Kode Member (kosong jika non-member): ");
        String kodeMember = input.nextLine().trim();
        System.out.print("Pilih Paket Bundling? (Y/T): ");
        boolean paket = input.nextLine().trim().equalsIgnoreCase("Y");

        Map<Barang, Integer> keranjang = new LinkedHashMap<>();
        boolean berhasil = paket ? pilihPaket(keranjang) : pilihBarang(keranjang);
        if (!berhasil || keranjang.isEmpty()) {
            System.out.println("Transaksi dibatalkan.");
            return;
        }

        // polymorphism: tipe interface, objeknya tergantung status member
        Transaksi transaksi = kodeMember.isEmpty()
                ? new PenjualanReguler(keranjang, input)
                : new PenjualanMember(keranjang, input);
        transaksi.prosesTransaksi();
    }

    private static boolean pilihPaket(Map<Barang, Integer> keranjang) {
        Barang aqua = cariBarang("BRG001");
        Barang roti = cariBarang("BRG002");
        if (aqua == null || roti == null) {
            System.out.println("Barang paket (BRG001 dan BRG002) belum ada di database.");
            return false;
        }

        System.out.println("Pilih Paket: 1. Hemat Sehat (Aqua + Roti) - "
                + PenjualanReguler.rupiah(aqua.getHarga() + roti.getHarga()));
        if (aqua.getStok() < 1 || roti.getStok() < 1) {
            System.out.println("Stok tidak mencukupi!");
            return false;
        }
        keranjang.put(aqua, 1);
        keranjang.put(roti, 1);
        return true;
    }

    private static boolean pilihBarang(Map<Barang, Integer> keranjang) {
        while (true) {
            System.out.print("ID Barang (kosong jika selesai): ");
            String id = input.nextLine().trim().toUpperCase();
            if (id.isEmpty()) {
                return true;
            }

            // pakai objek yang sama kalau barangnya sudah ada di keranjang
            Barang barang = null;
            for (Barang b : keranjang.keySet()) {
                if (b.getIdBarang().equals(id)) {
                    barang = b;
                }
            }
            if (barang == null) {
                barang = cariBarang(id);
            }
            if (barang == null) {
                System.out.println("Barang tidak ditemukan.");
                continue;
            }

            System.out.print("Jumlah: ");
            int jumlah;
            try {
                jumlah = Integer.parseInt(input.nextLine().trim());
            } catch (NumberFormatException e) {
                System.out.println("Jumlah harus berupa angka!");
                continue;
            }
            int totalJumlah = keranjang.getOrDefault(barang, 0) + jumlah;
            if (jumlah <= 0 || totalJumlah > barang.getStok()) {
                System.out.println("Jumlah tidak valid atau stok tidak mencukupi!");
                continue;
            }
            keranjang.put(barang, totalJumlah);
        }
    }

    private static Barang cariBarang(String id) {
        String sql = "SELECT * FROM barang WHERE id_barang = ?";
        try (Connection conn = KoneksiDB.getConnection()) {
            if (conn == null) {
                return null;
            }
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return new Barang(rs.getString("id_barang"), rs.getString("nama_barang"),
                                rs.getDouble("harga"), rs.getInt("stok"));
                    }
                }
            }
        } catch (SQLException e) {
            System.out.println("Error database: " + e.getMessage());
        }
        return null;
    }
}
