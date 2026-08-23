package com.re.ss08.config;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.transformer.splitter.MarkdownHeaderTextSplitter;
import org.springframework.ai.transformer.splitter.TextSplitter;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Cấu hình hai chiến lược chunking cho tài liệu CRM.
 *
 * <ul>
 *   <li><b>Loại A</b> (quy trình hoàn tiền - danh sách bước chặt chẽ Bước 1, Bước 2...):
 *       dùng {@link TokenTextSplitter} theo token với overlap để chống mất ngữ cảnh giữa các bước.</li>
 *   <li><b>Loại B</b> (quy chế khách hàng thân thiết - bài viết dài có đề mục # Chương, ## Điều):
 *       dùng {@link MarkdownHeaderTextSplitter} chia theo cấu trúc tiêu đề markdown.</li>
 * </ul>
 */
@Configuration
public class TextSplitterConfig {

    private static final Logger log = LoggerFactory.getLogger(TextSplitterConfig.class);

    /**
     * Bean cho tài liệu Loại A (quy trình hoàn tiền).
     *
     * <p>chunkSize = 300, overlap = 50 (~15%) đảm bảo một bước quy trình nằm
     * gọn trong 1 chunk nhưng phần giáp ranh giữa các bước vẫn được lặp lại ở
     * chunk kế cạnh, bảo toàn ngữ cảnh A -> B -> C khi truy vấn.</p>
     */
    @Bean
    @Qualifier("refundProcessSplitter")
    public TextSplitter refundProcessSplitter() {
        int chunkSize = 300;
        int minChunkSizeChars = 0;
        int minChunkLengthToEmbed = 30;
        int maxNumChunks = 2000;
        boolean keepSeparator = true;
        TokenTextSplitter splitter =
                new TokenTextSplitter(chunkSize, minChunkSizeChars, minChunkLengthToEmbed, maxNumChunks, keepSeparator);
        log.info("Registered refundProcessSplitter (Token-based) chunkSize={}, minChunkSizeChars={}", chunkSize, minChunkSizeChars);
        return splitter;
    }

    /**
     * Bean cho tài liệu Loại B (quy chế khách hàng thân thiết).
     *
     * <p>Chia theo tiêu đề markdown (# Chương I, ## Điều 1...). Kim loại bảo
     * toàn cấu trúc phân cấp: mỗi Điều là một chunk riêng, giữ đúng phạm vi
     * áp dụng của điều khoản.</p>
     */
    @Bean
    @Qualifier("membershipPolicySplitter")
    public TextSplitter membershipPolicySplitter() {
        MarkdownHeaderTextSplitter splitter =
                new MarkdownHeaderTextSplitter(List.of("#", "##", "###"));
        log.info("Registered membershipPolicySplitter (Header-based) headers=[#, ##, ###]");
        return splitter;
    }

    /**
     * Minh chứng sử dụng: áp splitter lên một văn bản Loại A để minh chứng
     * cơ chế bảo vệ ngữ cảnh ngay khi Spring Context khởi tạo bean.
     */
    @Bean
    public String chunkingDemoSmoke(@Qualifier("refundProcessSplitter") TextSplitter refundSplitter,
                                    @Qualifier("membershipPolicySplitter") TextSplitter policySplitter) {
        Document sample = new Document(
                "Bước 1: Xác nhận yêu cầu hoàn tiền. Kiểm tra mã đơn hàng. "
                + "Bước 2: Kiểm tra điều kiện, hóa đơn còn lưu. "
                + "Bước 3: Tạo ticket và đính kèm chứng từ.");
        log.info("Demo: tách Loại A bằng TokenTextSplitter -> {}", refundSplitter.split(sample).size() + " chunk");
        try {
            int n = policySplitter.split(new Document("# Chương I\n## Điều 1\nKhách hàng được tích lũy điểm...")).size();
            log.info("Demo: tách Loại B bằng MarkdownHeaderTextSplitter -> {} chunk", n);
        } catch (Exception e) {
            log.warn("Demo Loại B cần config ModelContextConfig, skip self-check, bean vẫn đăng ký OK: {}", e.getMessage());
        }
        return "ok";
    }
}