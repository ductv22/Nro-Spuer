Thư mục chongddos đã được tích hợp trực tiếp vào server Java.

Các file đang dùng:
- action.log: lịch sử block/unblock/cấu hình shield
- ip.txt: snapshot IP đang hoạt động / nghi vấn
- blocked_ips.txt: danh sách IP bị chặn (format: ip|expiresAtMillis|reason|firewall|permanent)
- allow_ips.txt: mỗi dòng 1 IP được bỏ qua bộ lọc

Legacy:
- legacy/chongddos.py, legacy/chongddosvv.py: script cũ bạn đã gửi, giữ lại để tham chiếu.

Lưu ý:
- Windows Firewall chỉ hoạt động khi server chạy trên Windows và tiến trình có quyền phù hợp.
- Đây là lớp phòng thủ ở tầng ứng dụng/JVM, vẫn nên kết hợp firewall/router/reverse proxy ở ngoài nếu có.
