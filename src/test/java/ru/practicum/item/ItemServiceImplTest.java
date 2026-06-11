package ru.practicum.item;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.practicum.common.InsufficientPermissionException;
import ru.practicum.common.NotFoundException;
import ru.practicum.item.dto.AddItemRequest;
import ru.practicum.item.dto.ItemDto;
import ru.practicum.item.dto.ModifyItemRequest;
import ru.practicum.item.model.Item;
import ru.practicum.user.User;
import ru.practicum.user.UserRepository;

import java.time.Instant;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ItemServiceImplTest {

    @Mock
    private ItemRepository repository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private UrlMetaDataRetriever urlMetaDataRetriever;

    @InjectMocks
    private ItemServiceImpl itemService;

    private User testUser;
    private Item testItem;
    private final long userId = 1L;
    private final long itemId = 100L;

    @BeforeEach
    void setUp() {
        testUser = new User();
        testUser.setId(userId);
        testUser.setFirstName("John");
        testUser.setLastName("Doe");

        testItem = new Item();
        testItem.setId(itemId);
        testItem.setUser(testUser);
        testItem.setUrl("https://example.com");
        testItem.setResolvedUrl("https://example.com");
        testItem.setTitle("Example Domain");
        testItem.setUnread(true);
        testItem.setDateResolved(Instant.now());  // Важно: установить текущую дату
        testItem.setTags(new HashSet<>());
    }

    @Test
    void addNewItem_ShouldCreateNewItem_WhenNotExists() {
        AddItemRequest request = new AddItemRequest();
        request.setUrl("https://example.com");
        request.setTags(Set.of("test"));

        UrlMetaDataRetriever.UrlMetadata metadata = createMetadata("https://example.com", "Example Domain");

        when(userRepository.findById(userId)).thenReturn(Optional.of(testUser));
        when(urlMetaDataRetriever.retrieve("https://example.com")).thenReturn(metadata);
        when(repository.findByUserAndResolvedUrl(any(User.class), anyString())).thenReturn(Optional.empty());
        when(repository.save(any(Item.class))).thenReturn(testItem);

        ItemDto result = itemService.addNewItem(userId, request);

        assertThat(result).isNotNull();
        verify(repository, times(1)).save(any(Item.class));
    }

    @Test
    void addNewItem_ShouldUpdateTags_WhenItemExists() {
        AddItemRequest request = new AddItemRequest();
        request.setUrl("https://example.com");
        request.setTags(Set.of("newTag"));

        UrlMetaDataRetriever.UrlMetadata metadata = createMetadata("https://example.com", "Example Domain");
        Item existingItem = new Item();
        existingItem.setId(itemId);
        existingItem.setUser(testUser);
        existingItem.setResolvedUrl("https://example.com");
        existingItem.setDateResolved(Instant.now());  // Установить дату
        existingItem.setTags(new HashSet<>(Set.of("oldTag")));

        when(userRepository.findById(userId)).thenReturn(Optional.of(testUser));
        when(urlMetaDataRetriever.retrieve("https://example.com")).thenReturn(metadata);
        when(repository.findByUserAndResolvedUrl(any(User.class), anyString())).thenReturn(Optional.of(existingItem));
        when(repository.save(any(Item.class))).thenReturn(existingItem);

        ItemDto result = itemService.addNewItem(userId, request);

        assertThat(result).isNotNull();
        assertThat(existingItem.getTags()).contains("newTag");
        verify(repository, times(1)).save(existingItem);
    }

    @Test
    void changeItem_ShouldUpdateReadStatusAndTags() {
        ModifyItemRequest request = ModifyItemRequest.of(itemId, true, Set.of("tag1", "tag2"), false);
        Item itemToUpdate = new Item();
        itemToUpdate.setId(itemId);
        itemToUpdate.setUser(testUser);
        itemToUpdate.setUnread(true);
        itemToUpdate.setDateResolved(Instant.now());  // Установить дату
        itemToUpdate.setTags(new HashSet<>());

        when(repository.findById(itemId)).thenReturn(Optional.of(itemToUpdate));
        when(repository.save(any(Item.class))).thenReturn(itemToUpdate);

        ItemDto result = itemService.changeItem(userId, request);

        assertThat(result).isNotNull();
        assertThat(itemToUpdate.isUnread()).isFalse();
        assertThat(itemToUpdate.getTags()).containsAll(Set.of("tag1", "tag2"));
        verify(repository, times(1)).save(itemToUpdate);
    }

    @Test
    void changeItem_ShouldReplaceTags_WhenReplaceTagsTrue() {
        ModifyItemRequest request = ModifyItemRequest.of(itemId, false, Set.of("newTag1", "newTag2"), true);
        Item itemToUpdate = new Item();
        itemToUpdate.setId(itemId);
        itemToUpdate.setUser(testUser);
        itemToUpdate.setUnread(true);
        itemToUpdate.setDateResolved(Instant.now());  // Установить дату
        itemToUpdate.setTags(new HashSet<>(Set.of("oldTag1", "oldTag2")));

        when(repository.findById(itemId)).thenReturn(Optional.of(itemToUpdate));
        when(repository.save(any(Item.class))).thenReturn(itemToUpdate);

        ItemDto result = itemService.changeItem(userId, request);

        assertThat(result).isNotNull();
        assertThat(itemToUpdate.getTags()).containsExactlyInAnyOrder("newTag1", "newTag2");
        assertThat(itemToUpdate.getTags()).hasSize(2);
        verify(repository, times(1)).save(itemToUpdate);
    }

    @Test
    void changeItem_ShouldThrowException_WhenItemNotFound() {
        ModifyItemRequest request = ModifyItemRequest.of(itemId, true, Set.of("tag"), false);

        when(repository.findById(itemId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> itemService.changeItem(userId, request))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("was not found");
    }

    @Test
    void changeItem_ShouldThrowException_WhenUserNotOwner() {
        User otherUser = new User();
        otherUser.setId(999L);

        ModifyItemRequest request = ModifyItemRequest.of(itemId, true, Set.of("tag"), false);
        Item itemFromOtherUser = new Item();
        itemFromOtherUser.setId(itemId);
        itemFromOtherUser.setUser(otherUser);

        when(repository.findById(itemId)).thenReturn(Optional.of(itemFromOtherUser));

        assertThatThrownBy(() -> itemService.changeItem(userId, request))
                .isInstanceOf(InsufficientPermissionException.class)
                .hasMessageContaining("You do not have permission");
    }

    @Test
    void getUserItems_ShouldReturnItemsByLastNamePrefix() {
        List<Item> items = List.of(testItem);
        when(repository.findItemsByLastNamePrefix("Doe")).thenReturn(items);

        List<ItemDto> result = itemService.getUserItems("Doe");

        assertThat(result).hasSize(1);
        verify(repository, times(1)).findItemsByLastNamePrefix("Doe");
    }

    private UrlMetaDataRetriever.UrlMetadata createMetadata(String url, String title) {
        return new UrlMetaDataRetriever.UrlMetadata() {
            @Override
            public String getNormalUrl() { return url; }
            @Override
            public String getResolvedUrl() { return url; }
            @Override
            public String getMimeType() { return "text"; }
            @Override
            public String getTitle() { return title; }
            @Override
            public boolean isHasImage() { return false; }
            @Override
            public boolean isHasVideo() { return false; }
            @Override
            public Instant getDateResolved() { return Instant.now(); }
        };
    }
}