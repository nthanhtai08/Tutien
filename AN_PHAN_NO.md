# Hệ thống Ấn (Phẫn Nộ, Băng Hà, Không Gian)

Paper 1.21.x, Java 21. Không dùng PacketEvents. **Chưa build và chưa thử trong game.**

## Bộ chiêu
| Ấn (tầng mở) | Skill 1 (Cấp 1) | Combo 2 (Cấp 10) | Skill 3 (Cấp 20) | Đòn kết (Cấp 30, Kim Đan) |
|---|---|---|---|---|
| Phẫn Nộ (1) | Huyết Trảm: quạt 120° | Lướt + 3 nhát | Gồng, xả nổ; đứng yên | Mưa huyết kiếm + bổ, scale máu mất |
| Băng Hà (2) | Hàn Băng Trảm | Nổ vỡ cộng dồn | Lãnh địa 6s | Mưa băng kiếm + vỡ băng |
| Không Gian (3) | Đặt neo, bấm lại để về | Hiện sau lưng địch | Vực: hút 50% sát thương, xả chia đều; ngồi khi xả = dồn 1 địch | Hút rồi chém 2 nhát |

Nội tại: Phẫn Nộ tăng sát thương/tốc đánh/tốc chạy theo máu mất. Băng Hà tích Hàn Khí mỗi đòn, đủ 5 thì đóng băng (chống khóa 8s).
Cấp, EXP, trần, Đạo Vận tính riêng từng Ấn. Tẩu hỏa và chế độ phím dùng chung. Dữ liệu Ấn Phẫn Nộ cũ giữ nguyên.

## Phím (cầm kiếm hoặc Ấn Phù)
| Hành động | PC | Bedrock / `/an mode mobile` |
|---|---|---|
| Bật Ấn / Đòn kết (x2) | Shift + chuột phải | Ngồi + chạm |
| Tắt Ấn | cúi nhìn đất + Shift + chuột phải | cúi nhìn đất + Ngồi + chạm |
| Skill 1 | Q | Ngồi + đánh |
| Combo 2 | Trái, Trái, Phải | đánh 3 lần, hoặc 2 lần rồi ngồi |
| Skill 3 | F | ngồi 2 lần, hoặc đổi tay |

Menu: `/an menu` (Floodgate: Cumulus Form, còn lại: rương). Lệnh: `/an chon <phan_no|bang_ha|khong_gian>`, `/an go`, `/an dotpha`, `/an mode`, `/an item`, `/an test <cấp>` (op).

## Cần model / resource pack riêng của bạn
| Phần | Cần làm | Gắn vào | Khi chưa có |
|---|---|---|---|
| Rồng bay quanh | model + animation (ModelEngine) + skill MythicMobs | `vfx.mythic-skills.dragon` | không hiện |
| Giáp hóa thân | model + animation + skill MythicMobs | `vfx.mythic-skills.armor` | không hiện |
| Ấn/vòng sau lưng | model trong resource pack | `vfx.wheel.blade/core.custom-model-data` | vòng kiếm vanilla |
| Mưa kiếm riêng | model trong resource pack | `vfx.rain.sword-<MATERIAL>` | kiếm vanilla |

Skill MythicMobs cũng cần tự gỡ model ở `vfx.mythic-skills.deactivate` (kể cả khi người chơi chết/thoát).
Model trên client Bedrock cần gói riêng phía Geyser.

## Logic và VFX thuần (không cần model)
Vòng kiếm xoay, trận đồ, đường chém, mảnh băng, cột, chữ tên đòn kết: Display Entity + particle. Bedrock nhận particle/title.

## Placeholder
`%seal_name%` `%seal_level%` `%seal_exp_pct%` `%seal_realm%` `%seal_mastery%` `%seal_cd_q%` `%seal_cd_f%` `%seal_finisher_ready%` `%seal_input_mode%` `%cultivation_realm%` `%cultivation_qi%` `%cultivation_breakthrough%`

## Checklist test
- [ ] `mvn -Pfree clean package` qua.
- [ ] Geyser: một chạm chỉ ra một chiêu (cả khi có đồ tay phụ).
- [ ] Bedrock: form mở được, bấm nút chạy đúng; ngồi + chạm bật được Ấn.
- [ ] Gồng trên cảm ứng: bấm lần 1 mở, lần 2 xả.
- [ ] Mũi kiếm hướng đúng (sai thì đổi `vfx.sword-angle-offset` thành -135).
- [ ] Thoát/chết/đổi world/tắt server giữa chiêu: không còn display ma, task, BossBar.
- [ ] Đổi Ấn không reset hồi chiêu, không giữ buff cũ.
- [ ] Vùng cấm PvP/cùng tông môn: không sát thương, không đóng băng, không kéo, không dịch chuyển.
- [ ] Neo/Thiểm Trảm không đưa người vào trong tường.
- [ ] Đủ Lv10 chưa phá cảnh: EXP không tăng.
- [ ] Vũ khí ghép vẫn dùng F/Q cũ; Shift+F, Shift+Q như cũ.

## Server đã có seals.yml cũ
Khóa mới tự lấy mặc định từ jar; muốn chỉnh thì chép thêm từ file mới.

## Rồng châu Á
- Trong game: dựng sẵn bằng BlockDisplay, hiện khi bật Ấn từ tầng `vfx.models.dragon-min-tier` (mặc định 4 = Nguyên Anh). Chỉnh ở `vfx.dragon`.
- ModelEngine: chép `models/an_rong.bbmodel` vào `plugins/ModelEngine/blueprints/`, chạy `/meg reload`, tạo skill MythicMobs gắn model `an_rong` bám theo người chơi, điền tên skill vào `vfx.mythic-skills.dragon` (bản dựng sẵn sẽ tự tắt).
- Animation `idle`/`walk` là uốn thân tại chỗ; việc bay vòng do skill đảm nhận.
- Sửa hình: chỉnh `models/gen.py` rồi chạy lại (cần Python + Pillow).
- Nhiều người bật cùng lúc mà lag thì tắt `vfx.dragon.enabled` hoặc tăng tầng yêu cầu.
