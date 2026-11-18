import struct
import zlib

def create_architecture_png(filename="d:/BaiS5CuoiKy/minimart/docs/kien-truc.png"):
    W, H = 1200, 900
    # Create RGBA or RGB grid: [H][W][3]
    pixels = bytearray(W * H * 3)

    def set_pixel(x, y, r, g, b):
        if 0 <= x < W and 0 <= y < H:
            idx = (y * W + x) * 3
            pixels[idx] = r
            pixels[idx + 1] = g
            pixels[idx + 2] = b

    # Background: #0F172A
    for i in range(0, len(pixels), 3):
        pixels[i] = 15
        pixels[i + 1] = 23
        pixels[i + 2] = 42

    def fill_rect(x1, y1, w, h, fill_rgb, border_rgb=None, border_w=2):
        r, g, b = fill_rgb
        for y in range(y1, y1 + h):
            for x in range(x1, x1 + w):
                set_pixel(x, y, r, g, b)
        if border_rgb:
            br, bg, bb = border_rgb
            for bw in range(border_w):
                for x in range(x1, x1 + w):
                    set_pixel(x, y1 + bw, br, bg, bb)
                    set_pixel(x, y1 + h - 1 - bw, br, bg, bb)
                for y in range(y1, y1 + h):
                    set_pixel(x1 + bw, y, br, bg, bb)
                    set_pixel(x1 + w - 1 - bw, y, br, bg, bb)

    def draw_line(x1, y1, x2, y2, rgb, width=2):
        # Bresenham's or simple line
        dx = abs(x2 - x1)
        dy = abs(y2 - y1)
        sx = 1 if x1 < x2 else -1
        sy = 1 if y1 < y2 else -1
        err = dx - dy
        x, y = x1, y1
        while True:
            for wx in range(-width//2, width//2 + 1):
                for wy in range(-width//2, width//2 + 1):
                    set_pixel(x + wx, y + wy, rgb[0], rgb[1], rgb[2])
            if x == x2 and y == y2:
                break
            e2 = 2 * err
            if e2 > -dy:
                err -= dy
                x += sx
            if e2 < dx:
                err += dx
                y += sy

    # Header Panel
    fill_rect(50, 20, 1100, 60, (30, 41, 59), (51, 65, 85), 2)
    # Legend
    fill_rect(820, 30, 310, 42, (15, 23, 42), (59, 130, 246), 1)

    # 1. CLIENT
    fill_rect(50, 140, 130, 90, (30, 41, 59), (148, 163, 184), 2)
    # 2. NGINX
    fill_rect(240, 140, 160, 90, (15, 118, 110), (20, 184, 166), 2)
    # 3. GATEWAY
    fill_rect(460, 140, 180, 90, (29, 78, 216), (96, 165, 250), 3)

    # 4 Services
    fill_rect(100, 320, 210, 110, (3, 105, 161), (56, 189, 248), 2)  # Catalog
    fill_rect(350, 320, 210, 110, (3, 105, 161), (56, 189, 248), 2)  # Customer
    fill_rect(600, 320, 210, 110, (3, 105, 161), (56, 189, 248), 2)  # Shipping
    fill_rect(850, 300, 240, 140, (109, 40, 217), (167, 139, 250), 3) # Order

    # PostgreSQL Database
    fill_rect(200, 500, 720, 110, (4, 120, 87), (52, 211, 153), 3)
    # 4 sub-db boxes
    fill_rect(220, 550, 150, 45, (6, 95, 70), (16, 185, 129), 2)
    fill_rect(390, 550, 150, 45, (6, 95, 70), (16, 185, 129), 2)
    fill_rect(560, 550, 150, 45, (6, 95, 70), (16, 185, 129), 2)
    fill_rect(730, 550, 150, 45, (6, 95, 70), (16, 185, 129), 2)

    # Observability: Monitoring (Prometheus + Grafana)
    fill_rect(50, 680, 440, 160, (30, 41, 59), (234, 88, 12), 2)
    fill_rect(70, 730, 180, 90, (194, 65, 12), (251, 146, 60), 2)
    fill_rect(280, 730, 180, 90, (154, 52, 18), (251, 146, 60), 2)

    # Observability: Logging (EFK)
    fill_rect(540, 680, 610, 160, (30, 41, 59), (217, 119, 6), 2)
    fill_rect(560, 730, 160, 90, (180, 83, 9), (245, 158, 11), 2)
    fill_rect(750, 730, 170, 90, (146, 64, 14), (245, 158, 11), 2)
    fill_rect(950, 730, 170, 90, (120, 53, 15), (245, 158, 11), 2)

    # Connect lines (Internal network - Sky blue)
    blue = (56, 189, 248)
    draw_line(180, 185, 240, 185, blue, 3) # Client -> Nginx
    draw_line(400, 185, 460, 185, blue, 3) # Nginx -> Gateway
    draw_line(550, 230, 205, 320, blue, 2) # GW -> Catalog
    draw_line(550, 230, 455, 320, blue, 2) # GW -> Customer
    draw_line(550, 230, 705, 320, blue, 2) # GW -> Shipping
    draw_line(640, 185, 850, 320, blue, 2) # GW -> Order

    # Order orchestration lines (Purple)
    purple = (167, 139, 250)
    draw_line(850, 360, 310, 360, purple, 2) # Order -> Catalog
    draw_line(850, 380, 560, 380, purple, 2) # Order -> Customer
    draw_line(850, 400, 810, 400, purple, 2) # Order -> Shipping

    # Services to DB (Green)
    green = (16, 185, 129)
    draw_line(205, 430, 295, 500, green, 2)
    draw_line(455, 430, 465, 500, green, 2)
    draw_line(705, 430, 635, 500, green, 2)
    draw_line(900, 440, 805, 500, green, 2)

    # Logging Driver lines (Orange)
    orange = (245, 158, 11)
    draw_line(100, 440, 80, 600, orange, 2)
    draw_line(80, 600, 560, 770, orange, 3) # Docker daemon -> Fluentd
    draw_line(720, 775, 750, 775, orange, 3) # Fluentd -> ES
    draw_line(920, 775, 950, 775, orange, 3) # ES -> Kibana

    # Compress PNG
    raw = bytearray()
    for y in range(H):
        raw.append(0) # filter None
        row_start = y * W * 3
        raw.extend(pixels[row_start:row_start + W * 3])

    compressed = zlib.compress(bytes(raw), 9)
    png = bytearray(b'\x89PNG\r\n\x1a\n')

    # IHDR
    ihdr = struct.pack('>IIBBBBB', W, H, 8, 2, 0, 0, 0)
    png.extend(struct.pack('>I', len(ihdr)))
    png.extend(b'IHDR')
    png.extend(ihdr)
    png.extend(struct.pack('>I', zlib.crc32(b'IHDR' + ihdr)))

    # IDAT
    png.extend(struct.pack('>I', len(compressed)))
    png.extend(b'IDAT')
    png.extend(compressed)
    png.extend(struct.pack('>I', zlib.crc32(b'IDAT' + compressed)))

    # IEND
    png.extend(struct.pack('>I', 0))
    png.extend(b'IEND')
    png.extend(struct.pack('>I', zlib.crc32(b'IEND')))

    with open(filename, 'wb') as f:
        f.write(png)
    print("Exported architecture diagram PNG:", filename)

if __name__ == '__main__':
    create_architecture_png()
