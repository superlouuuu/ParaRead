package com.example.data

import com.example.data.local.BookDao
import com.example.data.local.BookEntity
import com.example.data.local.BookPageEntity
import com.example.data.model.BookFormat
import com.example.data.model.ParsedPage

object SampleBooksSeeder {

    suspend fun seedIfEmpty(dao: BookDao) {
        if (dao.getBookCount() > 0) return

        val now = System.currentTimeMillis()
        seedBook(
            dao = dao,
            title = "Nghệ Thuật Đọc Tĩnh Lặng",
            author = "Minh Tâm",
            coverResName = "img_cover_quiet_mind_1796709941181",
            addedAt = now,
            pages = quietMindPages()
        )
        seedBook(
            dao = dao,
            title = "Hương Mùa Thu Hà Nội",
            author = "Vũ Hoàng",
            coverResName = "img_cover_autumn_tales_1796709940895",
            addedAt = now - 60_000L,
            pages = autumnTalesPages()
        )
    }

    private suspend fun seedBook(
        dao: BookDao,
        title: String,
        author: String,
        coverResName: String,
        addedAt: Long,
        pages: List<ParsedPage>
    ) {
        val totalParagraphs = pages.sumOf { it.paragraphs.size }
        val bookId = dao.insertBook(
            BookEntity(
                title = title,
                author = author,
                format = BookFormat.SAMPLE.name,
                filePath = "",
                coverResName = coverResName,
                totalPages = pages.size,
                totalParagraphs = totalParagraphs,
                addedAt = addedAt,
                isSample = true
            )
        )

        var runningIndex = 0
        val pageEntities = pages.map { page ->
            val entity = BookPageEntity(
                bookId = bookId,
                pageIndex = page.pageIndex,
                chapterTitle = page.chapterTitle,
                paragraphsJson = BookPageEntity.encodeParagraphs(page.paragraphs),
                paragraphCount = page.paragraphs.size,
                startGlobalParagraphIndex = runningIndex,
                isImageOnlyPdfPage = false
            )
            runningIndex += page.paragraphs.size
            entity
        }
        dao.insertPages(pageEntities)
    }

    private fun quietMindPages(): List<ParsedPage> = listOf(
        ParsedPage(
            pageIndex = 0,
            chapterTitle = "Chương 1 · Ánh Sáng Của Sự Tập Trung",
            paragraphs = listOf(
                "Chào mừng bạn đến với chế độ Đọc Tiêu Điểm. Khi mắt bạn chỉ cần dõi theo một đoạn văn duy nhất sáng rõ giữa trang giấy dịu mờ, tâm trí lập tức lắng lại khỏi nhịp cuộn vội vã thường ngày.",
                "Hãy thử chạm một lần bất kỳ trên trang để bước sang đoạn tiếp theo, hoặc chạm hai lần liên tiếp để lùi về đoạn vừa đọc. Mọi thao tác đều nhẹ nhàng như lật một trang giấy mỏng.",
                "Trong thế giới tràn ngập thông báo và dòng tin cuộn không ngừng, khả năng dừng lại trước một câu chữ hay đã trở thành một loại nghệ thuật hiếm hoi.",
                "Người đọc sâu không chạy đua theo số lượng trang sách mỗi tuần. Họ chọn sống trọn vẹn trong từng ý tưởng, để câu chữ kịp ngân vang trước khi khép lại.",
                "Khi các đoạn văn xung quanh dịu xuống thành bóng mờ, ngữ cảnh của cả trang vẫn hiện diện, nhưng ánh nhìn của bạn được giữ trọn nơi cốt lõi nhất."
            )
        ),
        ParsedPage(
            pageIndex = 1,
            chapterTitle = "Chương 1 · Ánh Sáng Của Sự Tập Trung",
            paragraphs = listOf(
                "Một buổi sáng yên tĩnh bên tách trà ấm và mười lăm phút đọc tập trung có thể thay đổi hoàn toàn tiết tấu của cả ngày dài.",
                "Đôi mắt con người vốn dễ bị phân tán bởi những khối chữ dày đặc. Chính cảm giác choáng ngợp trước một trang giấy kín chữ thường khiến ta đọc lướt hoặc bỏ cuộc giữa chừng.",
                "Bằng cách tách nhịp đọc thành từng đoạn rõ ràng, bộ não tiếp nhận thông tin theo từng cụm ý mạch lạc, giúp ghi nhớ lâu hơn và ít mỏi mắt hơn.",
                "Bạn cũng có thể nhập bất kỳ tệp PDF hay EPUB nào từ điện thoại để lưu trữ ngoại tuyến và đọc theo đúng nhịp điệu êm ái này."
            )
        ),
        ParsedPage(
            pageIndex = 2,
            chapterTitle = "Chương 2 · Nhịp Điệu Của Trang Sách",
            paragraphs = listOf(
                "Mỗi tác giả đều giấu một nhịp thở riêng sau dấu phẩy và dấu chấm. Có cuốn sách mang tiết tấu gấp gáp như cơn mưa rào đầu hạ, lại có cuốn chậm rãi như chiều thu trên triền đê.",
                "Khi ta đọc từng đoạn một, ta bắt đầu nghe thấy âm điệu bên trong văn bản. Những khoảng nghỉ giữa hai lần chạm chính là khoảng lặng để suy ngẫm.",
                "Nếu bắt gặp một câu văn chạm đến lòng mình, hãy lưu dấu trang ngay tại đoạn đó để bất cứ lúc nào cũng có thể quay lại trong một chạm.",
                "Đọc chậm không phải là đọc ít; đọc chậm là để mỗi cuốn sách thực sự ở lại bên ta sau khi trang cuối cùng khép xuống."
            )
        ),
        ParsedPage(
            pageIndex = 3,
            chapterTitle = "Chương 3 · Không Gian Đọc Ngoại Tuyến",
            paragraphs = listOf(
                "Có những khoảnh khắc tuyệt vời nhất để mở sách lại là lúc không có sóng mạng: trên một chuyến tàu đêm, dưới bóng cây công viên hay một buổi tối tắt hết thông báo.",
                "Một thư viện ngoại tuyến gọn gàng trên tay giống như chiếc tủ sách gỗ nhỏ luôn đồng hành, giữ trọn tiến độ đọc từng đoạn mà không cần kết nối internet.",
                "Khi bạn khép ứng dụng giữa một trang sách dở dang, dấu mốc vẫn chờ nguyên tại đúng đoạn văn cuối cùng bạn dừng mắt.",
                "Chúc bạn luôn tìm thấy sự bình yên và niềm vui khám phá trong từng đoạn chữ sáng lên trước mắt."
            )
        )
    )

    private fun autumnTalesPages(): List<ParsedPage> = listOf(
        ParsedPage(
            pageIndex = 0,
            chapterTitle = "I · Gió Heo May Về Phố Cũ",
            paragraphs = listOf(
                "Hà Nội đổi mùa không ồn ào. Chỉ một sớm mai mở cửa sổ, chạm phải làn gió se lạnh len qua tán sấu già, người ta chợt nhận ra mùa thu đã về tự bao giờ.",
                "Nắng thu không còn chói chang như tháng sáu mà dịu xuống thành thứ ánh sáng vàng mật ong, rải đều trên những bức tường vôi cũ và mái ngói rêu phong.",
                "Dưới mặt hồ Gươm phẳng lặng, bóng liễu rủ xuống mềm như nét bút thủy mặc. Bước chân người đi dạo buổi sớm dường như cũng chậm lại đôi phần.",
                "Từ góc phố nhỏ, hương cốm mới gói trong lá sen thoang thoảng bay theo gió, mang theo cả ký ức êm đềm của những mùa thu đã qua."
            )
        ),
        ParsedPage(
            pageIndex = 1,
            chapterTitle = "II · Đèn Lồng Bên Đầm Sen",
            paragraphs = listOf(
                "Chiều muộn ở Hồ Tây luôn có một vẻ trầm mặc rất riêng. Khi vầng mặt trời hạ thấp sau dãy nhà xa, mặt nước chuyển dần sang sắc lam thẫm rồi ánh lên màu đồng ấm.",
                "Những bông sen cuối mùa khẽ khép cánh, để lại hương thơm thanh khiết phảng phất trong hơi sương mỏng vừa dâng lên từ mặt hồ.",
                "Vài quán trà nhỏ ven đường bắt đầu thắp những ngọn đèn vàng ấm. Tiếng trò chuyện khe khẽ hòa cùng tiếng gió xào xạc qua những tán lá khô.",
                "Ngồi giữa khoảnh khắc giao hòa của trời đất ấy, mở vài trang sách cũ, lòng người bỗng thấy nhẹ bẫng như chưa từng có muộn phiền."
            )
        ),
        ParsedPage(
            pageIndex = 2,
            chapterTitle = "III · Hương Hoa Sữa Đêm Khuya",
            paragraphs = listOf(
                "Khi phố phường đã thưa ánh đèn xe, mùi hoa sữa từ những hàng cây ven đường Nguyễn Du mới thực sự lan tỏa trong không gian tĩnh mịch.",
                "Vầng trăng lưỡi liềm treo cao giữa nền trời đêm trong vắt, soi dịu xuống mặt đường lác đác vài chiếc lá vàng vừa lìa cành.",
                "Mùa thu rồi sẽ qua đi để nhường chỗ cho những cơn gió bấc đầu đông, nhưng dư vị dịu dàng của những đêm đọc sách yên bình ấy sẽ còn đọng lại mãi trong trí nhớ."
            )
        )
    )
}
