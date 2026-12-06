package com.jayden.motionstudio.desktop

import java.awt.BorderLayout
import java.awt.Color
import java.awt.Dimension
import java.awt.Font
import java.awt.Image
import java.awt.event.ComponentAdapter
import java.awt.event.ComponentEvent
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import javax.swing.*
import javax.swing.filechooser.FileNameExtensionFilter

private class StudioWindow : JFrame("Jayden Motion Studio") {
    private val preview = object : JPanel() {
        var source: BufferedImage? = null
        override fun paintComponent(g: java.awt.Graphics) {
            super.paintComponent(g)
            val image = source ?: run {
                g.color = Color(155, 165, 180)
                g.font = Font("SansSerif", Font.PLAIN, 18)
                val msg = "Buka gambar untuk mulai mengedit"
                val fm = g.fontMetrics
                g.drawString(msg, (width - fm.stringWidth(msg)) / 2, height / 2)
                return
            }
            val scale = minOf(width.toDouble() / image.width, height.toDouble() / image.height)
            val w = (image.width * scale).toInt().coerceAtLeast(1)
            val h = (image.height * scale).toInt().coerceAtLeast(1)
            val scaled: Image = image.getScaledInstance(w, h, Image.SCALE_SMOOTH)
            g.drawImage(scaled, (width - w) / 2, (height - h) / 2, null)
        }
    }
    private var currentFile: File? = null
    private val status = JLabel("Siap — pilih gambar untuk memulai")

    init {
        defaultCloseOperation = EXIT_ON_CLOSE
        minimumSize = Dimension(1000, 650)
        size = Dimension(1280, 800)
        setLocationRelativeTo(null)
        contentPane.background = Color(18, 22, 32)
        layout = BorderLayout()

        val header = JPanel(BorderLayout()).apply {
            background = Color(25, 31, 44)
            border = BorderFactory.createEmptyBorder(14, 18, 14, 18)
            add(JLabel("JAYDEN MOTION STUDIO").apply {
                foreground = Color.WHITE
                font = Font("SansSerif", Font.BOLD, 20)
            }, BorderLayout.WEST)
            val actions = JPanel().apply { isOpaque = false }
            actions.add(actionButton("Buka Gambar", ::openImage))
            actions.add(actionButton("Simpan Salinan", ::saveCopy))
            add(actions, BorderLayout.EAST)
        }
        add(header, BorderLayout.NORTH)

        preview.background = Color(12, 15, 22)
        preview.preferredSize = Dimension(850, 600)
        preview.border = BorderFactory.createEmptyBorder(12, 12, 12, 12)
        preview.addComponentListener(object : ComponentAdapter() {
            override fun componentResized(e: ComponentEvent?) = preview.repaint()
        })
        val center = JPanel(BorderLayout()).apply {
            background = Color(12, 15, 22)
            add(preview, BorderLayout.CENTER)
        }
        add(center, BorderLayout.CENTER)

        val side = JPanel().apply {
            preferredSize = Dimension(290, 0)
            background = Color(25, 31, 44)
            layout = BoxLayout(this, BoxLayout.Y_AXIS)
            border = BorderFactory.createEmptyBorder(18, 16, 18, 16)
        }
        side.add(sectionTitle("LIBRARY ASET"))
        side.add(info("120 LUT tersedia"))
        side.add(info("40 overlay tersedia"))
        side.add(info("112 stiker tersedia"))
        side.add(info("60 efek suara tersedia"))
        side.add(Box.createVerticalStrut(18))
        side.add(sectionTitle("MESIN EFEK"))
        side.add(info("Shader Android asli tersimpan di proyek."))
        side.add(info("Renderer desktop sedang dalam tahap porting; efek belum diterapkan pada gambar di build awal ini."))
        side.add(Box.createVerticalGlue())
        side.add(JLabel("Windows Desktop • Preview build").apply { foreground = Color(130, 145, 165) })
        add(side, BorderLayout.EAST)

        status.foreground = Color(190, 200, 215)
        status.border = BorderFactory.createEmptyBorder(8, 16, 8, 16)
        status.background = Color(25, 31, 44)
        status.isOpaque = true
        add(status, BorderLayout.SOUTH)
    }

    private fun actionButton(label: String, action: () -> Unit) = JButton(label).apply {
        addActionListener { action() }
        isFocusable = false
    }

    private fun sectionTitle(text: String) = JLabel(text).apply {
        foreground = Color(115, 190, 255)
        font = Font("SansSerif", Font.BOLD, 13)
        alignmentX = LEFT_ALIGNMENT
        border = BorderFactory.createEmptyBorder(0, 0, 10, 0)
    }

    private fun info(text: String) = JTextArea(text).apply {
        foreground = Color(220, 226, 236)
        background = Color(25, 31, 44)
        font = Font("SansSerif", Font.PLAIN, 13)
        lineWrap = true
        wrapStyleWord = true
        isEditable = false
        isFocusable = false
        alignmentX = LEFT_ALIGNMENT
        maximumSize = Dimension(260, 58)
        border = BorderFactory.createEmptyBorder(4, 0, 7, 0)
    }

    private fun openImage() {
        val chooser = JFileChooser().apply {
            dialogTitle = "Pilih gambar"
            fileFilter = FileNameExtensionFilter("Gambar", "jpg", "jpeg", "png", "webp", "bmp")
        }
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            val file = chooser.selectedFile
            try {
                val image = ImageIO.read(file) ?: error("Format gambar tidak didukung oleh Java ImageIO")
                currentFile = file
                preview.source = image
                preview.repaint()
                status.text = "${file.name} • ${image.width} × ${image.height}"
            } catch (e: Exception) {
                JOptionPane.showMessageDialog(this, "Gagal membuka gambar: ${e.message}", "Kesalahan", JOptionPane.ERROR_MESSAGE)
            }
        }
    }

    private fun saveCopy() {
        val image = preview.source ?: run {
            JOptionPane.showMessageDialog(this, "Buka gambar terlebih dahulu.")
            return
        }
        val chooser = JFileChooser().apply { selectedFile = File((currentFile?.nameWithoutExtension ?: "jayden-edit") + ".png") }
        if (chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            try {
                val out = chooser.selectedFile.let { if (it.extension.isBlank()) File(it.parentFile, it.name + ".png") else it }
                ImageIO.write(image, "png", out)
                status.text = "Salinan disimpan: ${out.name}"
            } catch (e: Exception) {
                JOptionPane.showMessageDialog(this, "Gagal menyimpan: ${e.message}", "Kesalahan", JOptionPane.ERROR_MESSAGE)
            }
        }
    }
}

fun main() {
    SwingUtilities.invokeLater {
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()) } catch (_: Exception) { }
        StudioWindow().isVisible = true
    }
}
