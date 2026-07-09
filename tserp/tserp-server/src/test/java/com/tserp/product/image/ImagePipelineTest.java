package com.tserp.product.image;

import cn.hutool.json.JSONUtil;
import com.tserp.infra.storage.FileStorage;
import com.tserp.product.entity.Listing;
import com.tserp.product.mapper.ListingMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.test.util.ReflectionTestUtils;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * T3.2 AC：处理→渠道规格图→listing.images 回写
 *
 * @author tserp
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ImagePipelineTest {

    private final BasicImageProcessor processor = new BasicImageProcessor();

    @Test
    @DisplayName("BasicImageProcessor: 任意尺寸 → 800×800 白底 JPEG")
    void processorProducesChannelSpec() throws Exception {
        BufferedImage src = new BufferedImage(1200, 300, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(src, "png", out);

        byte[] processed = processor.process(out.toByteArray(), 800);

        BufferedImage result = ImageIO.read(new ByteArrayInputStream(processed));
        assertEquals(800, result.getWidth());
        assertEquals(800, result.getHeight());
        // 顶部留白应为白色（等比缩放居中）
        assertEquals(0xFFFFFF, result.getRGB(400, 10) & 0xFFFFFF);
    }

    // ---- handleTask 回写 ----

    @Mock
    private FileStorage fileStorage;

    @Mock
    private ListingMapper listingMapper;

    @Mock
    private StringRedisTemplate redis;

    @Mock
    private ValueOperations<String, String> valueOps;

    @Mock
    private ImageProcessor mockProcessor;

    @Mock
    private com.tserp.wms.service.BookItemService bookItemService;

    @Mock
    private com.tserp.wms.service.BookItemImageService bookItemImageService;

    @InjectMocks
    private ImageTaskServiceImpl imageTaskService;

    @BeforeEach
    void setUp() {
        when(redis.opsForValue()).thenReturn(valueOps);
        ReflectionTestUtils.setField(imageTaskService, "mainSize", 800);
    }

    @Test
    @DisplayName("AC: handleTask 4图 → 处理存储 → listing.images 回写4个规格图URL → 任务DONE")
    void handleTaskWritesBackListingImages() {
        List<String> keys = List.of("images/orig/1/a.jpg", "images/orig/1/b.jpg",
                "images/orig/1/c.jpg", "images/orig/1/d.jpg");
        when(fileStorage.load(anyString())).thenReturn(new byte[]{1});
        when(mockProcessor.process(any(), eq(800))).thenReturn(new byte[]{2});
        when(fileStorage.store(anyString(), any(), anyString()))
                .thenAnswer(inv -> "/files/" + inv.getArgument(0));
        Listing listing = new Listing();
        listing.setId(1L);
        when(listingMapper.selectById(1L)).thenReturn(listing);

        imageTaskService.handleTask("t1", ImageTaskServiceImpl.TARGET_LISTING, 1L, keys);

        ArgumentCaptor<Listing> captor = ArgumentCaptor.forClass(Listing.class);
        verify(listingMapper).updateById(captor.capture());
        List<String> urls = JSONUtil.toList(captor.getValue().getImages(), String.class);
        assertEquals(4, urls.size());
        assertTrue(urls.get(0).contains("/main/"));
        verify(valueOps).set(eq("tserp:image:task:t1"), contains("DONE"), any());
    }

    @Test
    @DisplayName("处理异常 → 任务FAILED, 不回写")
    void handleTaskFailureMarksFailed() {
        when(fileStorage.load(anyString())).thenThrow(new RuntimeException("io error"));

        imageTaskService.handleTask("t2", ImageTaskServiceImpl.TARGET_LISTING, 1L, List.of("images/orig/1/a.jpg"));

        verify(listingMapper, org.mockito.Mockito.never()).updateById(any(Listing.class));
        verify(valueOps).set(eq("tserp:image:task:t2"), contains("FAILED"), any());
    }
}
