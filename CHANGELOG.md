# TuTienPlugin — Changelog
> Bản chỉnh sửa (không phải bản gốc của tác giả).

## Ghi chú cho bản phát hành kế tiếp
<!-- release-notes:start -->
- Cổng lửa, cổng tím, tia sét và mọi hiệu ứng phẳng trong resource pack chuyển thành model khối 3D; chiêu hệ /he vẽ bằng model 3D, mây sấm thay khói, bớt hạt khói. Chạy thêm `python3 models/gen_3d_he.py <thư mục pack>` sau gen_3d_pack.py.
- Băng Giá làm lại 4 chiêu: Đóng Băng Khung Hình, Mũi Thương Băng Giá, Gai Băng (15 ô), Khiên Băng (đỡ 3 đòn). Băng Tiễn giữ nguyên.
- Thêm 14 model khối 3D (chạy `python3 models/gen_3d_pack.py <thư mục pack>` sau mỗi lần dựng lại pack VFX); Adrenaline dùng model 3D và mảnh văng.
- Thêm `rank-icon` trong config.yml và `%tutien_rank_icon%`.
- Gỡ dòng máu Chi Phối Không Gian; người từng chọn được thức tỉnh lại dòng máu khác.
- Làm lại 4 chiêu chủ động Băng Giá.
- VFX tự vẽ bằng ItemDisplay cho 4 chiêu Băng mới; Adrenaline có thêm hình VFX cùng hạt cũ; item chiêu mới dùng đồ gốc của game; skill hệ giữ như cũ.
- Thêm lại Băng Tiễn làm chiêu Băng thứ 5.
- Chiêu không còn phá khối: Băng Tiễn chỉ văng mảnh băng, Cú Đấm Nghiêm Túc và cầu lửa không tạo hố.
- Phàm Nhân được tích linh khí (giết quái, thiền, vật phẩm); đột phá vẫn cần đủ 100 điểm nghề.
- Giết quái cộng ít nhất đúng số linh khí gốc (zombie +35); tin nhắn báo đúng số thực cộng.
- Thiền Định có thanh riêng trên đầu màn hình, cập nhật mỗi 0,5 giây; bảng bên phải hiện linh khí chính xác.
- Sửa Hắc Thiểm: đấm được khi đang cầm vật phẩm chiêu, đấm hụt vẫn ra đủ 4 đoạn; mỗi đoạn một VFX khối 3D riêng.
- Kẻ Săn Mồi: vòm kính đen bao kín, nhốt mọi người và sinh vật bên trong, gây mù, chậm, yếu.
- Chiêu Băng: thêm gai băng, mảnh băng bay quanh, vòng xung kích.
- Lôi Liên Hoàn: luôn giáng sét ở điểm ngắm, thêm tia sét nối giữa các mục tiêu.
- Vật phẩm 5 hệ chuyển từ ItemsAdder sang resource pack TuTien. Người có quyền tutien.admin dùng được /he.
- Người chơi tự kiếm đồ hệ: quái thù địch 20% rơi mảnh (trừ quái lồng spawn), mỗi 5 phút 15% có mảnh trên mặt đất. Gom 32 mảnh cùng hệ rồi chuột phải để ghép.
- Khối Băng Luyện Máu trong /menudongmau: ngồi và cầm chiêu, mỗi 0,5 giây +0,2 sát thương. Đập khối để cất.
- Vẽ lại texture Băng Tâm, 4 chiêu băng và khối luyện máu.
- Bị động: máu dưới 50% tăng 30% chỉ số; máu từ 10% trở xuống bất tử 3 giây (hồi 60 giây, đòn chí tử để lại 1% máu); 50% sát thương nhận vào cộng cho đòn kế tiếp (tối đa 20); còn 1% máu thì đòn kế tiếp x3.
- Lệnh mới /catbohuyetmach xacnhan: chết, mất toàn bộ tiến trình và đồ dòng máu. Thay cho /thuctinhdongmau huy.
- /thuctinhdongmau mở bảng chọn dòng máu: Băng Giá hoặc Adrenaline.
- Adrenaline dùng menu giống Băng, có thông thạo, tiến hóa, mở chiêu 1/2/3/4 tại 0/50/100/150 lượt và Khối Huyết Luyện.
- Thức Tỉnh: dùng bằng chuột phải hoặc tự kích hoạt dưới 30% máu; bá khí giữ địch ngoài 2,8 ô trong 8 giây; Hắc Thiểm 4 đoạn (hồi 90 giây).
- Nhịp Tim hồi phục và giảm sát thương; Cú Đấm Nghiêm Túc mạnh, rộng, xa hơn theo tiến hóa; Kẻ Săn Mồi mở rộng vòm theo tiến hóa.
- Sửa Cú Đấm Nghiêm Túc nổ mà không phá khối.
- Luyện máu: chiêu sát thương cộng sát thương, chiêu % cộng %, chiêu bất tử không luyện được.
- Làm lại VFX cho mọi chiêu Băng và Adrenaline.
- Chiêu hệ /he nhắm mục tiêu đang ngắm; mỗi đòn đánh +2% sát thương chiêu (tối đa +100%, mất sau 10 giây không đánh).
- Hỏa Thiên Thạch thành mưa 15 thiên thạch; Cuồng Phong được thay bằng Cửu Thiên Thần Lôi (15 đạo sét); tăng đòn và VFX cho các chiêu còn lại.
<!-- release-notes:end -->
