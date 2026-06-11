package ru.practicum.item;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import ru.practicum.item.dto.AddItemRequest;
import ru.practicum.item.dto.ItemDto;
import ru.practicum.item.dto.ModifyItemRequest;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class ItemControllerTest {

    @Mock
    private ItemService itemService;

    @InjectMocks
    private ItemController controller;

    private MockMvc mvc;
    private ObjectMapper objectMapper;
    private final long userId = 1L;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(controller).build();
        objectMapper = new ObjectMapper();
    }

    @Test
    void getItems_ShouldReturnListOfItems() throws Exception {
        List<ItemDto> items = Arrays.asList(
                createItemDto(1L, "https://example.com/1", "Item 1"),
                createItemDto(2L, "https://example.com/2", "Item 2")
        );

        when(itemService.getItems(any())).thenReturn(items);

        mvc.perform(get("/items")
                        .header("X-Later-User-Id", userId)
                        .param("state", "unread")
                        .param("contentType", "all")
                        .param("sort", "newest")
                        .param("limit", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id", is(1)))
                .andExpect(jsonPath("$[1].title", is("Item 2")));

        verify(itemService, times(1)).getItems(any());
    }

    @Test
    void getItems_ShouldHandleTagsParameter() throws Exception {
        List<ItemDto> items = List.of(createItemDto(1L, "https://example.com", "Test"));

        when(itemService.getItems(any())).thenReturn(items);

        mvc.perform(get("/items")
                        .header("X-Later-User-Id", userId)
                        .param("tags", "java", "spring"))
                .andExpect(status().isOk());

        verify(itemService, times(1)).getItems(any());
    }

    @Test
    void getItems_ShouldHandleAllPossibleParameters() throws Exception {
        List<ItemDto> items = List.of(createItemDto(1L, "https://example.com", "Test"));

        when(itemService.getItems(any())).thenReturn(items);

        mvc.perform(get("/items")
                        .header("X-Later-User-Id", userId)
                        .param("state", "read")
                        .param("contentType", "article")
                        .param("sort", "title")
                        .param("limit", "5")
                        .param("tags", "important", "urgent"))
                .andExpect(status().isOk());

        verify(itemService, times(1)).getItems(any());
    }

    @Test
    void getItemsByLastName_ShouldReturnItems() throws Exception {
        List<ItemDto> items = List.of(createItemDto(1L, "https://example.com", "Test"));

        when(itemService.getUserItems("Smith")).thenReturn(items);

        mvc.perform(get("/items")
                        .param("lastName", "Smith"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        verify(itemService, times(1)).getUserItems("Smith");
    }

    @Test
    void addItem_ShouldCreateAndReturnItem() throws Exception {
        AddItemRequest request = new AddItemRequest();
        request.setUrl("https://example.com");
        request.setTags(Set.of("java", "spring"));

        ItemDto createdItem = createItemDto(1L, "https://example.com", "Example Domain");

        when(itemService.addNewItem(eq(userId), any(AddItemRequest.class)))
                .thenReturn(createdItem);

        mvc.perform(post("/items")
                        .header("X-Later-User-Id", userId)
                        .content(objectMapper.writeValueAsString(request))
                        .characterEncoding(StandardCharsets.UTF_8)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(1)))
                .andExpect(jsonPath("$.title", is("Example Domain")));

        verify(itemService, times(1)).addNewItem(eq(userId), any(AddItemRequest.class));
    }

    @Test
    void addItem_ShouldHandleItemWithoutTags() throws Exception {
        AddItemRequest request = new AddItemRequest();
        request.setUrl("https://example.com");
        request.setTags(new HashSet<>());

        ItemDto createdItem = createItemDto(1L, "https://example.com", "Example");

        when(itemService.addNewItem(eq(userId), any(AddItemRequest.class)))
                .thenReturn(createdItem);

        mvc.perform(post("/items")
                        .header("X-Later-User-Id", userId)
                        .content(objectMapper.writeValueAsString(request))
                        .characterEncoding(StandardCharsets.UTF_8)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());

        verify(itemService, times(1)).addNewItem(eq(userId), any(AddItemRequest.class));
    }

    @Test
    void deleteItem_ShouldDeleteItem() throws Exception {
        long itemId = 100L;

        doNothing().when(itemService).deleteItem(userId, itemId);

        mvc.perform(delete("/items/{itemId}", itemId)
                        .header("X-Later-User-Id", userId))
                .andExpect(status().isOk());

        verify(itemService, times(1)).deleteItem(userId, itemId);
    }

    @Test
    void modifyItem_ShouldUpdateAndReturnItem() throws Exception {
        ModifyItemRequest request = ModifyItemRequest.of(1L, false, Set.of("updated", "tag"), true);
        ItemDto updatedItem = createItemDto(1L, "https://example.com", "Updated");

        when(itemService.changeItem(eq(userId), any(ModifyItemRequest.class)))
                .thenReturn(updatedItem);

        mvc.perform(patch("/items")
                        .header("X-Later-User-Id", userId)
                        .content(objectMapper.writeValueAsString(request))
                        .characterEncoding(StandardCharsets.UTF_8)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title", is("Updated")));

        verify(itemService, times(1)).changeItem(eq(userId), any(ModifyItemRequest.class));
    }

    @Test
    void modifyItem_ShouldHandleReplaceTagsFalse() throws Exception {
        ModifyItemRequest request = ModifyItemRequest.of(1L, true, Set.of("new"), false);
        ItemDto updatedItem = createItemDto(1L, "https://example.com", "Updated");

        when(itemService.changeItem(eq(userId), any(ModifyItemRequest.class)))
                .thenReturn(updatedItem);

        mvc.perform(patch("/items")
                        .header("X-Later-User-Id", userId)
                        .content(objectMapper.writeValueAsString(request))
                        .characterEncoding(StandardCharsets.UTF_8)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());

        verify(itemService, times(1)).changeItem(eq(userId), any(ModifyItemRequest.class));
    }

    private ItemDto createItemDto(Long id, String url, String title) {
        return ItemDto.builder()
                .id(id)
                .normalUrl(url)
                .resolvedUrl(url)
                .title(title)
                .hasImage(false)
                .hasVideo(false)
                .unread(true)
                .dateResolved("2024.01.01 12:00:00")
                .mimeType("text")
                .tags(new HashSet<>())
                .build();
    }
}