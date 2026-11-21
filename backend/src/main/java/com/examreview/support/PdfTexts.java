package com.examreview.support;

import com.examreview.common.BizException;
import com.examreview.common.ErrorCode;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;

import java.io.IOException;

public final class PdfTexts {
    public static final int MAX_BYTES = 5 * 1024 * 1024;
    public static final int MAX_PAGES = 20;

    private PdfTexts() {}

    public static String extract(byte[] bytes) {
        if (bytes == null || bytes.length == 0 || bytes.length > MAX_BYTES) {
            throw new BizException(ErrorCode.BAD_REQUEST, "PDF 不能为空，且不超过 5MB");
        }
        try (PDDocument document = PDDocument.load(bytes)) {
            int pages = document.getNumberOfPages();
            if (pages < 1 || pages > MAX_PAGES) {
                throw new BizException(ErrorCode.BAD_REQUEST, "PDF 只接受 1 到 20 页");
            }
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setStartPage(1);
            stripper.setEndPage(pages);
            String text = stripper.getText(document);
            if (text == null || text.trim().length() < 20) {
                throw new BizException(ErrorCode.BAD_REQUEST, "扫描版 PDF 不支持。请上传可以选中文字的 PDF，或改为 txt/md。");
            }
            return text.trim();
        } catch (BizException ex) {
            throw ex;
        } catch (IOException ex) {
            throw new BizException(ErrorCode.BAD_REQUEST, "PDF 无法读取。扫描版不支持。");
        }
    }
}
