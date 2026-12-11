package minimarketapp;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.text.NumberFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;
import java.util.Scanner;

public class PenjualanReguler implements Transaksi {
    private final Map<Barang, Integer> keranjang;
    private final Scanner input;

    public PenjualanReguler(Map<Barang, Integer> keranjang, Scanner input) {
        this.keranjang = keranjang;
        this.input = input;
    }

    @Override
    public void prosesTransaksi() {
        System.out.println("=== PENJUALAN REGULER ===");
        // penjualan biasa, tanpa diskon
        jualBarang(keranjang, 0, "NON-MEMBER", input);
    }

    // Dipakai juga oleh PenjualanMember, bedanya hanya besar diskon
    static void jualBarang(Map<Barang, Integer> keranjang, double persenDiskon,
                           String statusMember, Scanner input) {
        double total = 0;
        for (Map.Entry<Barang, Integer> item : keranjang.entrySet()) {
            total += item.getKey().getHarga() * item.getValue();
        }
        double diskon = total * persenDiskon;
        double bayar = total - diskon;

        System.out.println("Total Belanja : " + rupiah(total));
        if (diskon > 0) {
            System.out.println("Diskon Member : " + rupiah(diskon));
        }
        System.out.println("Total Bayar   : " + rupiah(bayar));
        System.out.print("Metode Bayar  : ");
        String metode = input.nextLine().trim();
        if (metode.isEmpty()) {
            metode = "Tunai";
        }

        LocalDateTime waktu = LocalDateTime.now();
        try (Connection conn = KoneksiDB.getConnection()) {
            if (conn == null) {
                return;
            }
            // semua query disimpan sekaligus, kalau ada yang gagal dibatalkan
            conn.setAutoCommit(false);
            try {
                String kode = buatKodeTransaksi(conn);
                int idTransaksi = simpanTransaksi(conn, kode, waktu, total,
                        diskon, bayar, metode, statusMember);

                for (Map.Entry<Barang, Integer> item : keranjang.entrySet()) {
                    Barang barang = item.getKey();
                    int jumlah = item.getValue();
                    barang.kurangiStok(jumlah);
                    simpanDetail(conn, idTransaksi, barang, jumlah);
                    updateStok(conn, barang);
                }
                conn.commit();
                cetakStruk(kode, waktu, keranjang, total, diskon, bayar);
            } catch (SQLException | IllegalArgumentException e) {
                conn.rollback();
                System.out.println("Transaksi gagal: " + e.getMessage());
            }
        } catch (SQLException e) {
            System.out.println("Error database: " + e.getMessage());
        }
    }

    private static String buatKodeTransaksi(Connection conn) throws SQLException {
        String sql = "SELECT COALESCE(MAX(id_transaksi), 0) + 1 FROM transaksi";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            return String.format("TRS%03d", rs.getInt(1));
        }
    }

    private static int simpanTransaksi(Connection conn, String kode, LocalDateTime waktu,
            double total, double diskon, double bayar, String metode,
            String statusMember) throws SQLException {
        String sql = "INSERT INTO transaksi (kode_transaksi, tanggal, total, diskon, "
                + "total_bayar, metode_pembayaran, status_member) VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, kode);
            ps.setTimestamp(2, Timestamp.valueOf(waktu));
            ps.setDouble(3, total);
            ps.setDouble(4, diskon);
            ps.setDouble(5, bayar);
            ps.setString(6, metode);
            ps.setString(7, statusMember);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    private static void simpanDetail(Connection conn, int idTransaksi, Barang barang,
            int jumlah) throws SQLException {
        String sql = "INSERT INTO detail_transaksi (id_transaksi, id_barang, jumlah, "
                + "harga, subtotal) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idTransaksi);
            ps.setString(2, barang.getIdBarang());
            ps.setInt(3, jumlah);
            ps.setDouble(4, barang.getHarga());
            ps.setDouble(5, barang.getHarga() * jumlah);
            ps.executeUpdate();
        }
    }

    private static void updateStok(Connection conn, Barang barang) throws SQLException {
        String sql = "UPDATE barang SET stok = ? WHERE id_barang = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, barang.getStok());
            ps.setString(2, barang.getIdBarang());
            ps.executeUpdate();
        }
    }

    private static void cetakStruk(String kode, LocalDateTime waktu,
            Map<Barang, Integer> keranjang, double total, double diskon, double bayar) {
        System.out.println("\n=== STRUK TRANSAKSI ===");
        System.out.println("No. Transaksi : " + kode);
        System.out.println("Tanggal       : "
                + waktu.format(DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm:ss")));
        String label = "Item          : ";
        for (Map.Entry<Barang, Integer> item : keranjang.entrySet()) {
            System.out.println(label + item.getKey().getNamaBarang() + " x " + item.getValue());
            label = "                ";
        }
        System.out.println("Total         : " + rupiah(total));
        System.out.println("Diskon        : " + rupiah(diskon));
        System.out.println("Bayar         : " + rupiah(bayar));
        System.out.println("Terima Kasih...:)");
    }

    static String rupiah(double nilai) {
        return "Rp " + NumberFormat.getIntegerInstance(Locale.forLanguageTag("id-ID")).format(nilai);
    }
}
