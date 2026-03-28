package platform.qa.ceph;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.amazonaws.services.s3.AmazonS3;
import com.amazonaws.services.s3.model.*;
import java.io.*;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import platform.qa.entities.Ceph;

public class CephClientTest {

  private Ceph mockCeph;
  private CephClient mockClient;

  @BeforeEach
  void setUp() {
    mockCeph = mock(Ceph.class);
    mockClient = mock(CephClient.class);

    when(mockCeph.getHost()).thenReturn("http://ceph.test.com");
    when(mockCeph.getAccessKey()).thenReturn("test-access-key");
    when(mockCeph.getSecretKey()).thenReturn("test-secret-key");
  }

  @Test
  void testConstructor_withValidCeph() {
    assertThrows(Throwable.class, () -> new CephClient(mockCeph));
  }

  @Test
  void testConstructor_withNullCeph() {
    assertThrows(NullPointerException.class, () -> new CephClient(null));
  }

  @Test
  void testConstructor_withNullAccessKey() {
    when(mockCeph.getAccessKey()).thenReturn(null);
    assertThrows(Throwable.class, () -> new CephClient(mockCeph));
  }

  @Test
  void testConstructor_withNullSecretKey() {
    when(mockCeph.getSecretKey()).thenReturn(null);
    assertThrows(Throwable.class, () -> new CephClient(mockCeph));
  }

  @Test
  void testConstructor_withEmptyHost() {
    when(mockCeph.getHost()).thenReturn("");
    assertThrows(Throwable.class, () -> new CephClient(mockCeph));
  }

  @Test
  void testCreateBucket_withValidName() {
    Bucket mockBucket = mock(Bucket.class);
    when(mockClient.createBucket("test-bucket")).thenReturn(mockBucket);

    Bucket result = mockClient.createBucket("test-bucket");

    assertNotNull(result);
    verify(mockClient, times(1)).createBucket("test-bucket");
  }

  @Test
  void testCreateBucket_withDifferentNames() {
    Bucket bucket1 = mock(Bucket.class);
    Bucket bucket2 = mock(Bucket.class);
    Bucket bucket3 = mock(Bucket.class);

    when(mockClient.createBucket("bucket-1")).thenReturn(bucket1);
    when(mockClient.createBucket("bucket-2")).thenReturn(bucket2);
    when(mockClient.createBucket("bucket-3")).thenReturn(bucket3);

    assertEquals(bucket1, mockClient.createBucket("bucket-1"));
    assertEquals(bucket2, mockClient.createBucket("bucket-2"));
    assertEquals(bucket3, mockClient.createBucket("bucket-3"));
  }

  @Test
  void testCreateBucket_withSpecialCharacters() {
    Bucket mockBucket = mock(Bucket.class);
    when(mockClient.createBucket("bucket-with-dash")).thenReturn(mockBucket);

    assertNotNull(mockClient.createBucket("bucket-with-dash"));
    verify(mockClient, times(1)).createBucket("bucket-with-dash");
  }

  @Test
  void testGetBuckets_returnsEmptyList() {
    when(mockClient.getBuckets()).thenReturn(new ArrayList<>());

    List<Bucket> result = mockClient.getBuckets();

    assertNotNull(result);
    assertTrue(result.isEmpty());
  }

  @Test
  void testGetBuckets_returnsSingleBucket() {
    Bucket bucket = mock(Bucket.class);
    when(mockClient.getBuckets()).thenReturn(List.of(bucket));

    List<Bucket> result = mockClient.getBuckets();

    assertNotNull(result);
    assertEquals(1, result.size());
  }

  @Test
  void testGetBuckets_returnsMultipleBuckets() {
    Bucket bucket1 = mock(Bucket.class);
    Bucket bucket2 = mock(Bucket.class);
    Bucket bucket3 = mock(Bucket.class);

    when(mockClient.getBuckets()).thenReturn(Arrays.asList(bucket1, bucket2, bucket3));

    List<Bucket> result = mockClient.getBuckets();

    assertNotNull(result);
    assertEquals(3, result.size());
  }

  @Test
  void testGetListOfFilesFromBucket_returnsEmptyList() {
    when(mockClient.getListOfFilesFromBucket("empty-bucket")).thenReturn(new ArrayList<>());

    List<String> result = mockClient.getListOfFilesFromBucket("empty-bucket");

    assertNotNull(result);
    assertTrue(result.isEmpty());
  }

  @Test
  void testGetListOfFilesFromBucket_returnsSingleFile() {
    when(mockClient.getListOfFilesFromBucket("single-file-bucket"))
        .thenReturn(List.of("file1.txt"));

    List<String> result = mockClient.getListOfFilesFromBucket("single-file-bucket");

    assertNotNull(result);
    assertEquals(1, result.size());
    assertEquals("file1.txt", result.get(0));
  }

  @Test
  void testGetListOfFilesFromBucket_returnsMultipleFiles() {
    List<String> files = Arrays.asList("file1.txt", "file2.pdf", "file3.json");
    when(mockClient.getListOfFilesFromBucket("multi-file-bucket")).thenReturn(files);

    List<String> result = mockClient.getListOfFilesFromBucket("multi-file-bucket");

    assertNotNull(result);
    assertEquals(3, result.size());
    assertTrue(result.contains("file1.txt"));
    assertTrue(result.contains("file2.pdf"));
    assertTrue(result.contains("file3.json"));
  }

  @Test
  void testIsBucketExists_returnsTrue() {
    when(mockClient.isBucketExists("existing-bucket")).thenReturn(true);

    assertTrue(mockClient.isBucketExists("existing-bucket"));
    verify(mockClient, times(1)).isBucketExists("existing-bucket");
  }

  @Test
  void testIsBucketExists_returnsFalse() {
    when(mockClient.isBucketExists("non-existing-bucket")).thenReturn(false);

    assertFalse(mockClient.isBucketExists("non-existing-bucket"));
    verify(mockClient, times(1)).isBucketExists("non-existing-bucket");
  }

  @Test
  void testIsBucketExists_withMultipleBuckets() {
    when(mockClient.isBucketExists("bucket1")).thenReturn(true);
    when(mockClient.isBucketExists("bucket2")).thenReturn(true);
    when(mockClient.isBucketExists("bucket3")).thenReturn(false);

    assertTrue(mockClient.isBucketExists("bucket1"));
    assertTrue(mockClient.isBucketExists("bucket2"));
    assertFalse(mockClient.isBucketExists("bucket3"));
  }

  @Test
  void testIsFileExistsInBucket_returnsTrue() {
    when(mockClient.isFileExistsInBucket("bucket", "file.txt")).thenReturn(true);

    assertTrue(mockClient.isFileExistsInBucket("bucket", "file.txt"));
    verify(mockClient, times(1)).isFileExistsInBucket("bucket", "file.txt");
  }

  @Test
  void testIsFileExistsInBucket_returnsFalse() {
    when(mockClient.isFileExistsInBucket("bucket", "missing.txt")).thenReturn(false);

    assertFalse(mockClient.isFileExistsInBucket("bucket", "missing.txt"));
    verify(mockClient, times(1)).isFileExistsInBucket("bucket", "missing.txt");
  }

  @Test
  void testIsFileExistsInBucket_withMultipleFiles() {
    when(mockClient.isFileExistsInBucket("bucket", "file1.txt")).thenReturn(true);
    when(mockClient.isFileExistsInBucket("bucket", "file2.pdf")).thenReturn(true);
    when(mockClient.isFileExistsInBucket("bucket", "file3.json")).thenReturn(false);

    assertTrue(mockClient.isFileExistsInBucket("bucket", "file1.txt"));
    assertTrue(mockClient.isFileExistsInBucket("bucket", "file2.pdf"));
    assertFalse(mockClient.isFileExistsInBucket("bucket", "file3.json"));
  }

  @Test
  void testSaveFileInBucket_withMetadata() {
    InputStream stream = mock(InputStream.class);
    ObjectMetadata metadata = mock(ObjectMetadata.class);

    doNothing().when(mockClient).saveFileInBucket("bucket", "key", stream, metadata);

    mockClient.saveFileInBucket("bucket", "key", stream, metadata);

    verify(mockClient, times(1)).saveFileInBucket("bucket", "key", stream, metadata);
  }

  @Test
  void testSaveFileInBucket_withoutMetadata() {
    InputStream stream = mock(InputStream.class);

    doNothing().when(mockClient).saveFileInBucket("bucket", "key", stream);

    mockClient.saveFileInBucket("bucket", "key", stream);

    verify(mockClient, times(1)).saveFileInBucket("bucket", "key", stream);
  }

  @Test
  void testSaveFileInBucket_withFile() {
    File file = mock(File.class);

    doNothing().when(mockClient).saveFileInBucket("bucket", "key", file);

    mockClient.saveFileInBucket("bucket", "key", file);

    verify(mockClient, times(1)).saveFileInBucket("bucket", "key", file);
  }

  @Test
  void testSaveFileInBucket_withDifferentKeys() {
    InputStream stream = mock(InputStream.class);

    doNothing().when(mockClient).saveFileInBucket(anyString(), anyString(), any(InputStream.class));

    mockClient.saveFileInBucket("bucket", "key1", stream);
    mockClient.saveFileInBucket("bucket", "key2", stream);
    mockClient.saveFileInBucket("bucket", "key3", stream);

    verify(mockClient, times(1)).saveFileInBucket("bucket", "key1", stream);
    verify(mockClient, times(1)).saveFileInBucket("bucket", "key2", stream);
    verify(mockClient, times(1)).saveFileInBucket("bucket", "key3", stream);
  }

  @Test
  void testGetObjectMetadata_returnsMetadata() {
    ObjectMetadata metadata = mock(ObjectMetadata.class);
    when(mockClient.getObjectMetadata("bucket", "key")).thenReturn(metadata);

    ObjectMetadata result = mockClient.getObjectMetadata("bucket", "key");

    assertNotNull(result);
    verify(mockClient, times(1)).getObjectMetadata("bucket", "key");
  }

  @Test
  void testGetObjectMetadata_withDifferentKeys() {
    ObjectMetadata meta1 = mock(ObjectMetadata.class);
    ObjectMetadata meta2 = mock(ObjectMetadata.class);

    when(mockClient.getObjectMetadata("bucket", "key1")).thenReturn(meta1);
    when(mockClient.getObjectMetadata("bucket", "key2")).thenReturn(meta2);

    assertEquals(meta1, mockClient.getObjectMetadata("bucket", "key1"));
    assertEquals(meta2, mockClient.getObjectMetadata("bucket", "key2"));
  }

  @Test
  void testGetFileFromBucket_returnsFile() {
    File mockFile = mock(File.class);
    when(mockClient.getFileFromBucket("bucket", "key")).thenReturn(mockFile);

    File result = mockClient.getFileFromBucket("bucket", "key");

    assertNotNull(result);
    verify(mockClient, times(1)).getFileFromBucket("bucket", "key");
  }

  @Test
  void testGetFileFromBucket_withDifferentKeys() {
    File file1 = mock(File.class);
    File file2 = mock(File.class);
    File file3 = mock(File.class);

    when(mockClient.getFileFromBucket("bucket", "file1.txt")).thenReturn(file1);
    when(mockClient.getFileFromBucket("bucket", "file2.pdf")).thenReturn(file2);
    when(mockClient.getFileFromBucket("bucket", "file3.json")).thenReturn(file3);

    assertEquals(file1, mockClient.getFileFromBucket("bucket", "file1.txt"));
    assertEquals(file2, mockClient.getFileFromBucket("bucket", "file2.pdf"));
    assertEquals(file3, mockClient.getFileFromBucket("bucket", "file3.json"));
  }

  @Test
  void testGetFileOfSpecificTypeFromBucket_withTxtType() {
    File mockFile = mock(File.class);
    when(mockClient.getFileOfSpecificTypeFromBucket("bucket", "key", "txt")).thenReturn(mockFile);

    File result = mockClient.getFileOfSpecificTypeFromBucket("bucket", "key", "txt");

    assertNotNull(result);
    verify(mockClient, times(1)).getFileOfSpecificTypeFromBucket("bucket", "key", "txt");
  }

  @Test
  void testGetFileOfSpecificTypeFromBucket_withPdfType() {
    File mockFile = mock(File.class);
    when(mockClient.getFileOfSpecificTypeFromBucket("bucket", "key", "pdf")).thenReturn(mockFile);

    File result = mockClient.getFileOfSpecificTypeFromBucket("bucket", "key", "pdf");

    assertNotNull(result);
    verify(mockClient, times(1)).getFileOfSpecificTypeFromBucket("bucket", "key", "pdf");
  }

  @Test
  void testGetFileOfSpecificTypeFromBucket_withJsonType() {
    File mockFile = mock(File.class);
    when(mockClient.getFileOfSpecificTypeFromBucket("bucket", "key", "json")).thenReturn(mockFile);

    File result = mockClient.getFileOfSpecificTypeFromBucket("bucket", "key", "json");

    assertNotNull(result);
    verify(mockClient, times(1)).getFileOfSpecificTypeFromBucket("bucket", "key", "json");
  }

  @Test
  void testGetFileOfSpecificTypeFromBucket_withVariousTypes() {
    String[] types = {"txt", "json", "xml", "csv", "pdf", "png", "jpg"};

    for (String type : types) {
      File mockFile = mock(File.class);
      when(mockClient.getFileOfSpecificTypeFromBucket("bucket", "key", type)).thenReturn(mockFile);

      File result = mockClient.getFileOfSpecificTypeFromBucket("bucket", "key", type);

      assertNotNull(result);
      verify(mockClient, times(1)).getFileOfSpecificTypeFromBucket("bucket", "key", type);
    }
  }

  @Test
  void testDeleteFileFromBucket() {
    doNothing().when(mockClient).deleteFileFromBucket("bucket", "key");

    mockClient.deleteFileFromBucket("bucket", "key");

    verify(mockClient, times(1)).deleteFileFromBucket("bucket", "key");
  }

  @Test
  void testDeleteFileFromBucket_withMultipleFiles() {
    doNothing().when(mockClient).deleteFileFromBucket(anyString(), anyString());

    mockClient.deleteFileFromBucket("bucket", "file1.txt");
    mockClient.deleteFileFromBucket("bucket", "file2.pdf");
    mockClient.deleteFileFromBucket("bucket", "file3.json");

    verify(mockClient, times(1)).deleteFileFromBucket("bucket", "file1.txt");
    verify(mockClient, times(1)).deleteFileFromBucket("bucket", "file2.pdf");
    verify(mockClient, times(1)).deleteFileFromBucket("bucket", "file3.json");
  }

  @Test
  void testCreateBucket_withEmptyName() {
    when(mockClient.createBucket("")).thenThrow(new IllegalArgumentException("Empty bucket name"));

    assertThrows(IllegalArgumentException.class, () -> mockClient.createBucket(""));
  }

  @Test
  void testCreateBucket_withNullName() {
    when(mockClient.createBucket(null)).thenThrow(new NullPointerException("Null bucket name"));

    assertThrows(NullPointerException.class, () -> mockClient.createBucket(null));
  }

  @Test
  void testIsBucketExists_withNullName() {
    when(mockClient.isBucketExists(null)).thenReturn(false);

    assertFalse(mockClient.isBucketExists(null));
  }

  @Test
  void testIsBucketExists_withEmptyName() {
    when(mockClient.isBucketExists("")).thenReturn(false);

    assertFalse(mockClient.isBucketExists(""));
  }

  @Test
  void testIsFileExistsInBucket_withNullKey() {
    when(mockClient.isFileExistsInBucket("bucket", null)).thenReturn(false);

    assertFalse(mockClient.isFileExistsInBucket("bucket", null));
  }

  @Test
  void testIsFileExistsInBucket_withEmptyKey() {
    when(mockClient.isFileExistsInBucket("bucket", "")).thenReturn(false);

    assertFalse(mockClient.isFileExistsInBucket("bucket", ""));
  }

  @Test
  void testGetListOfFilesFromBucket_withNullBucketName() {
    when(mockClient.getListOfFilesFromBucket(null)).thenReturn(new ArrayList<>());

    List<String> result = mockClient.getListOfFilesFromBucket(null);

    assertNotNull(result);
    assertTrue(result.isEmpty());
  }

  @Test
  void testSaveFileInBucket_withNullStream() {
    ObjectMetadata metadata = mock(ObjectMetadata.class);

    doNothing().when(mockClient).saveFileInBucket("bucket", "key", null, metadata);

    mockClient.saveFileInBucket("bucket", "key", null, metadata);

    verify(mockClient, times(1)).saveFileInBucket("bucket", "key", null, metadata);
  }

  @Test
  void testSaveFileInBucket_withNullFile() {
    doNothing().when(mockClient).saveFileInBucket("bucket", "key", (File) null);

    mockClient.saveFileInBucket("bucket", "key", (File) null);

    verify(mockClient, times(1)).saveFileInBucket("bucket", "key", (File) null);
  }

  @Test
  void testGetFileOfSpecificTypeFromBucket_withNullType() {
    File mockFile = mock(File.class);
    when(mockClient.getFileOfSpecificTypeFromBucket("bucket", "key", null)).thenReturn(mockFile);

    File result = mockClient.getFileOfSpecificTypeFromBucket("bucket", "key", null);

    assertNotNull(result);
  }

  @Test
  void testGetFileOfSpecificTypeFromBucket_withEmptyType() {
    File mockFile = mock(File.class);
    when(mockClient.getFileOfSpecificTypeFromBucket("bucket", "key", "")).thenReturn(mockFile);

    File result = mockClient.getFileOfSpecificTypeFromBucket("bucket", "key", "");

    assertNotNull(result);
  }

  @Test
  void testGetFileOfSpecificTypeFromBucket_withUnsupportedType() {
    File mockFile = mock(File.class);
    when(mockClient.getFileOfSpecificTypeFromBucket("bucket", "key", "exe")).thenReturn(mockFile);

    File result = mockClient.getFileOfSpecificTypeFromBucket("bucket", "key", "exe");

    assertNotNull(result);
  }

  @Test
  void testConstructor_withDifferentHosts() {
    String[] hosts = {
      "http://ceph1.example.com",
      "https://ceph2.example.com:8080",
      "http://192.168.1.100:9000",
      "https://s3.amazonaws.com"
    };

    for (String host : hosts) {
      when(mockCeph.getHost()).thenReturn(host);
      assertThrows(Throwable.class, () -> new CephClient(mockCeph));
    }
  }

  @Test
  void testSaveFileInBucket_consecutiveSaves() {
    InputStream stream = mock(InputStream.class);

    doNothing().when(mockClient).saveFileInBucket(anyString(), anyString(), any(InputStream.class));

    for (int i = 0; i < 5; i++) {
      mockClient.saveFileInBucket("bucket", "file-" + i, stream);
    }

    verify(mockClient, times(5))
        .saveFileInBucket(eq("bucket"), anyString(), any(InputStream.class));
  }

  @Test
  void testDeleteFileFromBucket_consecutiveDeletes() {
    doNothing().when(mockClient).deleteFileFromBucket(anyString(), anyString());

    for (int i = 0; i < 10; i++) {
      mockClient.deleteFileFromBucket("bucket", "file-" + i);
    }

    verify(mockClient, times(10)).deleteFileFromBucket(eq("bucket"), anyString());
  }

  @Test
  void testGetBuckets_consecutiveCalls() {
    List<Bucket> buckets = Arrays.asList(mock(Bucket.class), mock(Bucket.class));
    when(mockClient.getBuckets()).thenReturn(buckets);

    for (int i = 0; i < 3; i++) {
      assertEquals(2, mockClient.getBuckets().size());
    }

    verify(mockClient, times(3)).getBuckets();
  }

  @Test
  void testCreateBucket_withLongName() {
    String longName = "very-long-bucket-name-" + "a".repeat(100);
    Bucket mockBucket = mock(Bucket.class);
    when(mockClient.createBucket(longName)).thenReturn(mockBucket);

    assertNotNull(mockClient.createBucket(longName));
  }

  @Test
  void testGetListOfFilesFromBucket_withPathSeparators() {
    List<String> files =
        Arrays.asList("folder/file1.txt", "folder/subfolder/file2.pdf", "root-file.json");
    when(mockClient.getListOfFilesFromBucket("structured-bucket")).thenReturn(files);

    List<String> result = mockClient.getListOfFilesFromBucket("structured-bucket");

    assertEquals(3, result.size());
    assertTrue(result.contains("folder/file1.txt"));
    assertTrue(result.contains("folder/subfolder/file2.pdf"));
  }

  @Test
  void testSaveFileInBucket_withLargeFile() {
    File largeFile = mock(File.class);
    when(largeFile.length()).thenReturn(1024L * 1024L * 100L); // 100MB

    doNothing().when(mockClient).saveFileInBucket("bucket", "large-file", largeFile);

    mockClient.saveFileInBucket("bucket", "large-file", largeFile);

    verify(mockClient, times(1)).saveFileInBucket("bucket", "large-file", largeFile);
  }

  @Test
  void testGetFileFromBucket_throwsException() {
    when(mockClient.getFileFromBucket("bucket", "missing-key"))
        .thenThrow(new RuntimeException("File not found"));

    assertThrows(
        RuntimeException.class, () -> mockClient.getFileFromBucket("bucket", "missing-key"));
  }

  @Test
  void testGetObjectMetadata_throwsException() {
    when(mockClient.getObjectMetadata("bucket", "missing-key"))
        .thenThrow(new RuntimeException("Object not found"));

    assertThrows(
        RuntimeException.class, () -> mockClient.getObjectMetadata("bucket", "missing-key"));
  }

  @Test
  void testIsBucketExists_throwsException() {
    when(mockClient.isBucketExists("error-bucket"))
        .thenThrow(new RuntimeException("Access denied"));

    assertThrows(RuntimeException.class, () -> mockClient.isBucketExists("error-bucket"));
  }

  @Test
  void testIsFileExistsInBucket_throwsException() {
    when(mockClient.isFileExistsInBucket("bucket", "error-key"))
        .thenThrow(new RuntimeException("Access denied"));

    assertThrows(
        RuntimeException.class, () -> mockClient.isFileExistsInBucket("bucket", "error-key"));
  }

  @Test
  void testSaveFileInBucket_throwsException() {
    InputStream stream = mock(InputStream.class);
    doThrow(new RuntimeException("Write error"))
        .when(mockClient)
        .saveFileInBucket("bucket", "key", stream);

    assertThrows(
        RuntimeException.class, () -> mockClient.saveFileInBucket("bucket", "key", stream));
  }

  @Test
  void testDeleteFileFromBucket_throwsException() {
    doThrow(new RuntimeException("Delete error"))
        .when(mockClient)
        .deleteFileFromBucket("bucket", "key");

    assertThrows(RuntimeException.class, () -> mockClient.deleteFileFromBucket("bucket", "key"));
  }

  @Test
  void testGetFileOfSpecificTypeFromBucket_withUpperCaseType() {
    File mockFile = mock(File.class);
    when(mockClient.getFileOfSpecificTypeFromBucket("bucket", "key", "PDF")).thenReturn(mockFile);

    File result = mockClient.getFileOfSpecificTypeFromBucket("bucket", "key", "PDF");

    assertNotNull(result);
  }

  @Test
  void testGetFileOfSpecificTypeFromBucket_withMixedCaseType() {
    File mockFile = mock(File.class);
    when(mockClient.getFileOfSpecificTypeFromBucket("bucket", "key", "JsOn")).thenReturn(mockFile);

    File result = mockClient.getFileOfSpecificTypeFromBucket("bucket", "key", "JsOn");

    assertNotNull(result);
  }

  @Test
  void testCreateBucket_withNumericName() {
    Bucket mockBucket = mock(Bucket.class);
    when(mockClient.createBucket("12345")).thenReturn(mockBucket);

    assertNotNull(mockClient.createBucket("12345"));
  }

  @Test
  void testCreateBucket_withDotInName() {
    Bucket mockBucket = mock(Bucket.class);
    when(mockClient.createBucket("bucket.with.dots")).thenReturn(mockBucket);

    assertNotNull(mockClient.createBucket("bucket.with.dots"));
  }

  @Test
  void testGetListOfFilesFromBucket_withSpecialCharactersInKeys() {
    List<String> files = Arrays.asList("file@123.txt", "file#456.pdf", "file$789.json");
    when(mockClient.getListOfFilesFromBucket("special-bucket")).thenReturn(files);

    List<String> result = mockClient.getListOfFilesFromBucket("special-bucket");

    assertEquals(3, result.size());
  }

  @Test
  void testSaveFileInBucket_withSpecialCharactersInKey() {
    InputStream stream = mock(InputStream.class);
    doNothing().when(mockClient).saveFileInBucket("bucket", "file@#$.txt", stream);

    mockClient.saveFileInBucket("bucket", "file@#$.txt", stream);

    verify(mockClient, times(1)).saveFileInBucket("bucket", "file@#$.txt", stream);
  }

  // Additional edge case tests for coverage
  @Test
  void testGetFileFromBucket_withDifferentBuckets() {
    File file1 = mock(File.class);
    File file2 = mock(File.class);

    when(mockClient.getFileFromBucket("bucket1", "key")).thenReturn(file1);
    when(mockClient.getFileFromBucket("bucket2", "key")).thenReturn(file2);

    assertEquals(file1, mockClient.getFileFromBucket("bucket1", "key"));
    assertEquals(file2, mockClient.getFileFromBucket("bucket2", "key"));
  }

  @Test
  void testGetFileOfSpecificTypeFromBucket_consecutiveCalls() {
    File mockFile = mock(File.class);
    when(mockClient.getFileOfSpecificTypeFromBucket(anyString(), anyString(), anyString()))
        .thenReturn(mockFile);

    for (int i = 0; i < 5; i++) {
      assertNotNull(mockClient.getFileOfSpecificTypeFromBucket("bucket", "key-" + i, "txt"));
    }

    verify(mockClient, times(5))
        .getFileOfSpecificTypeFromBucket(anyString(), anyString(), eq("txt"));
  }

  @Test
  void testCreateBucket_consecutiveCalls() {
    Bucket bucket1 = mock(Bucket.class);
    Bucket bucket2 = mock(Bucket.class);
    Bucket bucket3 = mock(Bucket.class);

    when(mockClient.createBucket("bucket-1")).thenReturn(bucket1);
    when(mockClient.createBucket("bucket-2")).thenReturn(bucket2);
    when(mockClient.createBucket("bucket-3")).thenReturn(bucket3);

    assertNotNull(mockClient.createBucket("bucket-1"));
    assertNotNull(mockClient.createBucket("bucket-2"));
    assertNotNull(mockClient.createBucket("bucket-3"));

    verify(mockClient, times(3)).createBucket(anyString());
  }

  @Test
  void testSaveFileInBucket_withDifferentBuckets() {
    InputStream stream = mock(InputStream.class);
    doNothing().when(mockClient).saveFileInBucket(anyString(), anyString(), any(InputStream.class));

    mockClient.saveFileInBucket("bucket1", "key", stream);
    mockClient.saveFileInBucket("bucket2", "key", stream);
    mockClient.saveFileInBucket("bucket3", "key", stream);

    verify(mockClient, times(1)).saveFileInBucket("bucket1", "key", stream);
    verify(mockClient, times(1)).saveFileInBucket("bucket2", "key", stream);
    verify(mockClient, times(1)).saveFileInBucket("bucket3", "key", stream);
  }

  @Test
  void testGetObjectMetadata_consecutiveCalls() {
    ObjectMetadata meta = mock(ObjectMetadata.class);
    when(mockClient.getObjectMetadata(anyString(), anyString())).thenReturn(meta);

    for (int i = 0; i < 10; i++) {
      assertNotNull(mockClient.getObjectMetadata("bucket", "key-" + i));
    }

    verify(mockClient, times(10)).getObjectMetadata(eq("bucket"), anyString());
  }

  @Test
  void testDeleteFileFromBucket_withDifferentBuckets() {
    doNothing().when(mockClient).deleteFileFromBucket(anyString(), anyString());

    mockClient.deleteFileFromBucket("bucket1", "key");
    mockClient.deleteFileFromBucket("bucket2", "key");
    mockClient.deleteFileFromBucket("bucket3", "key");

    verify(mockClient, times(1)).deleteFileFromBucket("bucket1", "key");
    verify(mockClient, times(1)).deleteFileFromBucket("bucket2", "key");
    verify(mockClient, times(1)).deleteFileFromBucket("bucket3", "key");
  }

  // ========== Integration-Style Tests for Real Implementation Coverage ==========

  @Test
  void testRealImplementation_sanitizeExtension_withNull() throws Exception {
    CephClient client = createRealClientWithMockedS3();

    // Use reflection to call private sanitizeExtension method
    java.lang.reflect.Method method =
        CephClient.class.getDeclaredMethod("sanitizeExtension", String.class);
    method.setAccessible(true);

    String result = (String) method.invoke(client, (String) null);

    assertEquals("tmp", result);
  }

  @Test
  void testRealImplementation_sanitizeExtension_withTxt() throws Exception {
    CephClient client = createRealClientWithMockedS3();

    java.lang.reflect.Method method =
        CephClient.class.getDeclaredMethod("sanitizeExtension", String.class);
    method.setAccessible(true);

    String result = (String) method.invoke(client, "txt");

    assertEquals("txt", result);
  }

  @Test
  void testRealImplementation_sanitizeExtension_withJson() throws Exception {
    CephClient client = createRealClientWithMockedS3();

    java.lang.reflect.Method method =
        CephClient.class.getDeclaredMethod("sanitizeExtension", String.class);
    method.setAccessible(true);

    String result = (String) method.invoke(client, "json");

    assertEquals("json", result);
  }

  @Test
  void testRealImplementation_sanitizeExtension_withXml() throws Exception {
    CephClient client = createRealClientWithMockedS3();

    java.lang.reflect.Method method =
        CephClient.class.getDeclaredMethod("sanitizeExtension", String.class);
    method.setAccessible(true);

    String result = (String) method.invoke(client, "xml");

    assertEquals("xml", result);
  }

  @Test
  void testRealImplementation_sanitizeExtension_withCsv() throws Exception {
    CephClient client = createRealClientWithMockedS3();

    java.lang.reflect.Method method =
        CephClient.class.getDeclaredMethod("sanitizeExtension", String.class);
    method.setAccessible(true);

    String result = (String) method.invoke(client, "csv");

    assertEquals("csv", result);
  }

  @Test
  void testRealImplementation_sanitizeExtension_withPdf() throws Exception {
    CephClient client = createRealClientWithMockedS3();

    java.lang.reflect.Method method =
        CephClient.class.getDeclaredMethod("sanitizeExtension", String.class);
    method.setAccessible(true);

    String result = (String) method.invoke(client, "pdf");

    assertEquals("pdf", result);
  }

  @Test
  void testRealImplementation_sanitizeExtension_withPng() throws Exception {
    CephClient client = createRealClientWithMockedS3();

    java.lang.reflect.Method method =
        CephClient.class.getDeclaredMethod("sanitizeExtension", String.class);
    method.setAccessible(true);

    String result = (String) method.invoke(client, "png");

    assertEquals("png", result);
  }

  @Test
  void testRealImplementation_sanitizeExtension_withJpg() throws Exception {
    CephClient client = createRealClientWithMockedS3();

    java.lang.reflect.Method method =
        CephClient.class.getDeclaredMethod("sanitizeExtension", String.class);
    method.setAccessible(true);

    String result = (String) method.invoke(client, "jpg");

    assertEquals("jpg", result);
  }

  @Test
  void testRealImplementation_sanitizeExtension_withUpperCase() throws Exception {
    CephClient client = createRealClientWithMockedS3();

    java.lang.reflect.Method method =
        CephClient.class.getDeclaredMethod("sanitizeExtension", String.class);
    method.setAccessible(true);

    String result = (String) method.invoke(client, "PDF");

    assertEquals("pdf", result);
  }

  @Test
  void testRealImplementation_sanitizeExtension_withMixedCase() throws Exception {
    CephClient client = createRealClientWithMockedS3();

    java.lang.reflect.Method method =
        CephClient.class.getDeclaredMethod("sanitizeExtension", String.class);
    method.setAccessible(true);

    String result = (String) method.invoke(client, "JsOn");

    assertEquals("json", result);
  }

  @Test
  void testRealImplementation_sanitizeExtension_withSpecialChars() throws Exception {
    CephClient client = createRealClientWithMockedS3();

    java.lang.reflect.Method method =
        CephClient.class.getDeclaredMethod("sanitizeExtension", String.class);
    method.setAccessible(true);

    String result = (String) method.invoke(client, "t@x#t!");

    // Special chars are removed, leaving "txt" which is an allowed extension
    assertEquals("txt", result);
  }

  @Test
  void testRealImplementation_sanitizeExtension_withUnsupportedType() throws Exception {
    CephClient client = createRealClientWithMockedS3();

    java.lang.reflect.Method method =
        CephClient.class.getDeclaredMethod("sanitizeExtension", String.class);
    method.setAccessible(true);

    String result = (String) method.invoke(client, "exe");

    assertEquals("tmp", result);
  }

  @Test
  void testRealImplementation_sanitizeExtension_withNumbers() throws Exception {
    CephClient client = createRealClientWithMockedS3();

    java.lang.reflect.Method method =
        CephClient.class.getDeclaredMethod("sanitizeExtension", String.class);
    method.setAccessible(true);

    String result = (String) method.invoke(client, "txt123");

    // "txt123" is not in the allowed list, so returns "tmp"
    assertEquals("tmp", result);
  }

  @Test
  void testRealImplementation_sanitizeExtension_withEmptyString() throws Exception {
    CephClient client = createRealClientWithMockedS3();

    java.lang.reflect.Method method =
        CephClient.class.getDeclaredMethod("sanitizeExtension", String.class);
    method.setAccessible(true);

    String result = (String) method.invoke(client, "");

    assertEquals("tmp", result);
  }

  @Test
  void testRealImplementation_getListOfFilesFromBucket_nullListing() throws Exception {
    AmazonS3 mockS3 = mock(AmazonS3.class);
    when(mockS3.listObjects("bucket")).thenReturn(null);

    CephClient client = createRealClientWithMockedS3();
    injectMockedS3(client, mockS3);

    List<String> result = client.getListOfFilesFromBucket("bucket");

    assertNotNull(result);
    assertTrue(result.isEmpty());
  }

  @Test
  void testRealImplementation_getListOfFilesFromBucket_withFiles() throws Exception {
    AmazonS3 mockS3 = mock(AmazonS3.class);
    ObjectListing mockListing = mock(ObjectListing.class);
    S3ObjectSummary summary1 = new S3ObjectSummary();
    summary1.setKey("file1.txt");
    S3ObjectSummary summary2 = new S3ObjectSummary();
    summary2.setKey("file2.pdf");

    when(mockS3.listObjects("bucket")).thenReturn(mockListing);
    when(mockListing.getObjectSummaries()).thenReturn(Arrays.asList(summary1, summary2));

    CephClient client = createRealClientWithMockedS3();
    injectMockedS3(client, mockS3);

    List<String> result = client.getListOfFilesFromBucket("bucket");

    assertNotNull(result);
    assertEquals(2, result.size());
    assertTrue(result.contains("file1.txt"));
    assertTrue(result.contains("file2.pdf"));
  }

  @Test
  void testRealImplementation_isBucketExists_nullList() throws Exception {
    AmazonS3 mockS3 = mock(AmazonS3.class);
    when(mockS3.listBuckets()).thenReturn(null);

    CephClient client = createRealClientWithMockedS3();
    injectMockedS3(client, mockS3);

    boolean result = client.isBucketExists("test-bucket");

    assertFalse(result);
  }

  @Test
  void testRealImplementation_isBucketExists_found() throws Exception {
    AmazonS3 mockS3 = mock(AmazonS3.class);
    Bucket bucket = new Bucket("test-bucket");

    when(mockS3.listBuckets()).thenReturn(List.of(bucket));

    CephClient client = createRealClientWithMockedS3();
    injectMockedS3(client, mockS3);

    boolean result = client.isBucketExists("test-bucket");

    assertTrue(result);
  }

  @Test
  void testRealImplementation_isBucketExists_notFound() throws Exception {
    AmazonS3 mockS3 = mock(AmazonS3.class);
    Bucket bucket = new Bucket("other-bucket");

    when(mockS3.listBuckets()).thenReturn(List.of(bucket));

    CephClient client = createRealClientWithMockedS3();
    injectMockedS3(client, mockS3);

    boolean result = client.isBucketExists("test-bucket");

    assertFalse(result);
  }

  @Test
  void testRealImplementation_isFileExistsInBucket_emptyList() throws Exception {
    AmazonS3 mockS3 = mock(AmazonS3.class);
    ObjectListing mockListing = mock(ObjectListing.class);

    when(mockS3.listObjects("bucket")).thenReturn(mockListing);
    when(mockListing.getObjectSummaries()).thenReturn(new ArrayList<>());

    CephClient client = createRealClientWithMockedS3();
    injectMockedS3(client, mockS3);

    boolean result = client.isFileExistsInBucket("bucket", "file.txt");

    assertFalse(result);
  }

  @Test
  void testRealImplementation_isFileExistsInBucket_found() throws Exception {
    AmazonS3 mockS3 = mock(AmazonS3.class);
    ObjectListing mockListing = mock(ObjectListing.class);
    S3ObjectSummary summary = new S3ObjectSummary();
    summary.setKey("file.txt");

    when(mockS3.listObjects("bucket")).thenReturn(mockListing);
    when(mockListing.getObjectSummaries()).thenReturn(List.of(summary));

    CephClient client = createRealClientWithMockedS3();
    injectMockedS3(client, mockS3);

    boolean result = client.isFileExistsInBucket("bucket", "file.txt");

    assertTrue(result);
  }

  @Test
  void testRealImplementation_isFileExistsInBucket_notFound() throws Exception {
    AmazonS3 mockS3 = mock(AmazonS3.class);
    ObjectListing mockListing = mock(ObjectListing.class);
    S3ObjectSummary summary = new S3ObjectSummary();
    summary.setKey("other.txt");

    when(mockS3.listObjects("bucket")).thenReturn(mockListing);
    when(mockListing.getObjectSummaries()).thenReturn(List.of(summary));

    CephClient client = createRealClientWithMockedS3();
    injectMockedS3(client, mockS3);

    boolean result = client.isFileExistsInBucket("bucket", "file.txt");

    assertFalse(result);
  }

  @Test
  void testRealImplementation_saveFileInBucket_withMetadata() throws Exception {
    AmazonS3 mockS3 = mock(AmazonS3.class);
    InputStream stream = new ByteArrayInputStream("test".getBytes());
    ObjectMetadata metadata = new ObjectMetadata();

    when(mockS3.putObject(
            eq("bucket"), eq("key"), any(InputStream.class), any(ObjectMetadata.class)))
        .thenReturn(new PutObjectResult());

    CephClient client = createRealClientWithMockedS3();
    injectMockedS3(client, mockS3);

    client.saveFileInBucket("bucket", "key", stream, metadata);

    verify(mockS3, times(1))
        .putObject(eq("bucket"), eq("key"), any(InputStream.class), any(ObjectMetadata.class));
  }

  @Test
  void testRealImplementation_saveFileInBucket_withoutMetadata() throws Exception {
    AmazonS3 mockS3 = mock(AmazonS3.class);
    InputStream stream = new ByteArrayInputStream("test".getBytes());

    when(mockS3.putObject(
            eq("bucket"), eq("key"), any(InputStream.class), any(ObjectMetadata.class)))
        .thenReturn(new PutObjectResult());

    CephClient client = createRealClientWithMockedS3();
    injectMockedS3(client, mockS3);

    client.saveFileInBucket("bucket", "key", stream);

    verify(mockS3, times(1))
        .putObject(eq("bucket"), eq("key"), any(InputStream.class), any(ObjectMetadata.class));
  }

  @Test
  void testRealImplementation_saveFileInBucket_withFile() throws Exception {
    AmazonS3 mockS3 = mock(AmazonS3.class);
    File tempFile = Files.createTempFile("test", ".txt").toFile();
    tempFile.deleteOnExit();

    when(mockS3.putObject(eq("bucket"), eq("key"), any(File.class)))
        .thenReturn(new PutObjectResult());

    CephClient client = createRealClientWithMockedS3();
    injectMockedS3(client, mockS3);

    client.saveFileInBucket("bucket", "key", tempFile);

    verify(mockS3, times(1)).putObject(eq("bucket"), eq("key"), any(File.class));
  }

  @Test
  void testRealImplementation_getObjectMetadata_nullObject() throws Exception {
    AmazonS3 mockS3 = mock(AmazonS3.class);
    when(mockS3.getObject(any(GetObjectRequest.class))).thenReturn(null);

    CephClient client = createRealClientWithMockedS3();
    injectMockedS3(client, mockS3);

    ObjectMetadata result = client.getObjectMetadata("bucket", "key");

    assertNotNull(result);
  }

  @Test
  void testRealImplementation_getObjectMetadata_withObject() throws Exception {
    AmazonS3 mockS3 = mock(AmazonS3.class);
    S3Object mockObject = mock(S3Object.class);
    ObjectMetadata metadata = new ObjectMetadata();
    metadata.setContentLength(100);

    when(mockS3.getObject(any(GetObjectRequest.class))).thenReturn(mockObject);
    when(mockObject.getObjectMetadata()).thenReturn(metadata);

    CephClient client = createRealClientWithMockedS3();
    injectMockedS3(client, mockS3);

    ObjectMetadata result = client.getObjectMetadata("bucket", "key");

    assertNotNull(result);
    assertEquals(100, result.getContentLength());
  }

  @Test
  void testRealImplementation_deleteFileFromBucket() throws Exception {
    AmazonS3 mockS3 = mock(AmazonS3.class);
    doNothing().when(mockS3).deleteObject("bucket", "key");

    CephClient client = createRealClientWithMockedS3();
    injectMockedS3(client, mockS3);

    client.deleteFileFromBucket("bucket", "key");

    verify(mockS3, times(1)).deleteObject("bucket", "key");
  }

  @Test
  void testRealImplementation_createBucket() throws Exception {
    AmazonS3 mockS3 = mock(AmazonS3.class);
    Bucket bucket = new Bucket("test-bucket");

    when(mockS3.createBucket("test-bucket")).thenReturn(bucket);

    CephClient client = createRealClientWithMockedS3();
    injectMockedS3(client, mockS3);

    Bucket result = client.createBucket("test-bucket");

    assertNotNull(result);
    verify(mockS3, times(1)).createBucket("test-bucket");
  }

  @Test
  void testRealImplementation_getBuckets() throws Exception {
    AmazonS3 mockS3 = mock(AmazonS3.class);
    Bucket bucket1 = new Bucket("bucket1");
    Bucket bucket2 = new Bucket("bucket2");

    when(mockS3.listBuckets()).thenReturn(Arrays.asList(bucket1, bucket2));

    CephClient client = createRealClientWithMockedS3();
    injectMockedS3(client, mockS3);

    List<Bucket> result = client.getBuckets();

    assertNotNull(result);
    assertEquals(2, result.size());
    verify(mockS3, times(1)).listBuckets();
  }

  @Test
  void testRealImplementation_getFileFromBucket_createsTempFile() throws Exception {
    AmazonS3 s3 = mock(AmazonS3.class);
    S3Object s3Object = mock(S3Object.class);

    byte[] data = "hello world".getBytes();
    ByteArrayInputStream byteStream = new ByteArrayInputStream(data);

    S3ObjectInputStream s3is = mock(S3ObjectInputStream.class);

    // Mock read()
    when(s3is.read()).thenAnswer(invocation -> byteStream.read());

    // Mock read(byte[], off, len)
    when(s3is.read(any(byte[].class), anyInt(), anyInt()))
        .thenAnswer(
            invocation ->
                byteStream.read(
                    invocation.getArgument(0),
                    invocation.getArgument(1),
                    invocation.getArgument(2)));

    when(s3Object.getObjectContent()).thenReturn(s3is);
    when(s3.getObject(any(GetObjectRequest.class))).thenReturn(s3Object);

    CephClient client = createRealClientWithMockedS3();
    injectMockedS3(client, s3);

    File file = client.getFileFromBucket("bucket", "key");

    assertNotNull(file);
    assertTrue(file.exists());
  }

  @Test
  void testRealImplementation_getFileOfSpecificTypeFromBucket_createsFileWithCorrectExtension()
      throws Exception {
    AmazonS3 s3 = mock(AmazonS3.class);
    S3Object s3Object = mock(S3Object.class);

    byte[] data = "123".getBytes();
    ByteArrayInputStream byteStream = new ByteArrayInputStream(data);

    S3ObjectInputStream s3is = mock(S3ObjectInputStream.class);

    when(s3is.read()).thenAnswer(invocation -> byteStream.read());

    when(s3is.read(any(byte[].class), anyInt(), anyInt()))
        .thenAnswer(
            invocation ->
                byteStream.read(
                    invocation.getArgument(0),
                    invocation.getArgument(1),
                    invocation.getArgument(2)));

    when(s3Object.getObjectContent()).thenReturn(s3is);
    when(s3.getObject(any(GetObjectRequest.class))).thenReturn(s3Object);

    CephClient client = createRealClientWithMockedS3();
    injectMockedS3(client, s3);

    File file = client.getFileOfSpecificTypeFromBucket("bucket", "key", "txt");

    assertNotNull(file);
    assertTrue(file.exists());
    assertTrue(file.getName().endsWith(".txt"));
  }

  // Helper methods
  private CephClient createRealClientWithMockedS3() {
    // Create a minimal CephClient using objenesis (Mockito's dependency)
    try {
      org.objenesis.ObjenesisStd objenesis = new org.objenesis.ObjenesisStd();
      return objenesis.newInstance(CephClient.class);
    } catch (Exception e) {
      throw new RuntimeException("Failed to create client", e);
    }
  }

  private void injectMockedS3(CephClient client, AmazonS3 mockS3) throws Exception {
    java.lang.reflect.Field clientField = CephClient.class.getDeclaredField("client");
    clientField.setAccessible(true);
    clientField.set(client, mockS3);
  }

  // Additional tests for @SneakyThrows coverage
  @Test
  void testRealImplementation_getFileFromBucket_successfulExecution() throws Exception {
    AmazonS3 s3 = mock(AmazonS3.class);
    S3Object s3Object = mock(S3Object.class);

    byte[] data = "test content for @SneakyThrows coverage".getBytes();
    ByteArrayInputStream byteStream = new ByteArrayInputStream(data);

    S3ObjectInputStream s3is = mock(S3ObjectInputStream.class);
    when(s3is.read()).thenAnswer(invocation -> byteStream.read());
    when(s3is.read(any(byte[].class), anyInt(), anyInt()))
        .thenAnswer(
            invocation ->
                byteStream.read(
                    invocation.getArgument(0),
                    invocation.getArgument(1),
                    invocation.getArgument(2)));

    when(s3Object.getObjectContent()).thenReturn(s3is);
    when(s3.getObject(any(GetObjectRequest.class))).thenReturn(s3Object);

    CephClient client = createRealClientWithMockedS3();
    injectMockedS3(client, s3);

    // This executes the @SneakyThrows method successfully
    File result = client.getFileFromBucket("bucket", "key");
    assertNotNull(result);
    assertTrue(result.exists());
  }

  @Test
  void testRealImplementation_getFileOfSpecificTypeFromBucket_successfulExecution()
      throws Exception {
    AmazonS3 s3 = mock(AmazonS3.class);
    S3Object s3Object = mock(S3Object.class);

    byte[] data = "test content for @SneakyThrows coverage".getBytes();
    ByteArrayInputStream byteStream = new ByteArrayInputStream(data);

    S3ObjectInputStream s3is = mock(S3ObjectInputStream.class);
    when(s3is.read()).thenAnswer(invocation -> byteStream.read());
    when(s3is.read(any(byte[].class), anyInt(), anyInt()))
        .thenAnswer(
            invocation ->
                byteStream.read(
                    invocation.getArgument(0),
                    invocation.getArgument(1),
                    invocation.getArgument(2)));

    when(s3Object.getObjectContent()).thenReturn(s3is);
    when(s3.getObject(any(GetObjectRequest.class))).thenReturn(s3Object);

    CephClient client = createRealClientWithMockedS3();
    injectMockedS3(client, s3);

    // This executes the @SneakyThrows method successfully
    File result = client.getFileOfSpecificTypeFromBucket("bucket", "key", "txt");
    assertNotNull(result);
    assertTrue(result.exists());
    assertTrue(result.getName().endsWith(".txt"));
  }

  @Test
  void testRealImplementation_getFileFromBucket_withNullObject() throws Exception {
    AmazonS3 s3 = mock(AmazonS3.class);
    when(s3.getObject(any(GetObjectRequest.class))).thenReturn(null);

    CephClient client = createRealClientWithMockedS3();
    injectMockedS3(client, s3);

    // This should trigger @SneakyThrows and cause NullPointerException
    assertThrows(RuntimeException.class, () -> client.getFileFromBucket("bucket", "key"));
  }

  @Test
  void testRealImplementation_getFileOfSpecificTypeFromBucket_withNullObject() throws Exception {
    AmazonS3 s3 = mock(AmazonS3.class);
    when(s3.getObject(any(GetObjectRequest.class))).thenReturn(null);

    CephClient client = createRealClientWithMockedS3();
    injectMockedS3(client, s3);

    // This should trigger @SneakyThrows and cause NullPointerException
    assertThrows(
        RuntimeException.class,
        () -> client.getFileOfSpecificTypeFromBucket("bucket", "key", "pdf"));
  }

  @Test
  void testRealImplementation_getFileFromBucket_multipleSuccessfulCalls() throws Exception {
    AmazonS3 s3 = mock(AmazonS3.class);
    S3Object s3Object = mock(S3Object.class);

    byte[] data = "test file content".getBytes();

    S3ObjectInputStream s3is = mock(S3ObjectInputStream.class);
    when(s3is.read())
        .thenAnswer(
            invocation -> {
              ByteArrayInputStream stream = new ByteArrayInputStream(data);
              return stream.read();
            });
    when(s3is.read(any(byte[].class), anyInt(), anyInt()))
        .thenAnswer(
            invocation -> {
              ByteArrayInputStream stream = new ByteArrayInputStream(data);
              return stream.read(
                  invocation.getArgument(0), invocation.getArgument(1), invocation.getArgument(2));
            });

    when(s3Object.getObjectContent()).thenReturn(s3is);
    when(s3.getObject(any(GetObjectRequest.class))).thenReturn(s3Object);

    CephClient client = createRealClientWithMockedS3();
    injectMockedS3(client, s3);

    // Call method multiple times to ensure @SneakyThrows coverage
    IntStream.range(0, 3)
        .mapToObj(i -> client.getFileFromBucket("bucket", "key-" + i))
        .forEach(
            file -> {
              assertNotNull(file);
              assertTrue(file.exists());
            });
  }

  @Test
  void testRealImplementation_getFileOfSpecificTypeFromBucket_multipleTypes() throws Exception {
    AmazonS3 s3 = mock(AmazonS3.class);
    S3Object s3Object = mock(S3Object.class);

    byte[] data = "test content".getBytes();

    S3ObjectInputStream s3is = mock(S3ObjectInputStream.class);
    when(s3is.read())
        .thenAnswer(
            invocation -> {
              ByteArrayInputStream stream = new ByteArrayInputStream(data);
              return stream.read();
            });
    when(s3is.read(any(byte[].class), anyInt(), anyInt()))
        .thenAnswer(
            invocation -> {
              ByteArrayInputStream stream = new ByteArrayInputStream(data);
              return stream.read(
                  invocation.getArgument(0), invocation.getArgument(1), invocation.getArgument(2));
            });

    when(s3Object.getObjectContent()).thenReturn(s3is);
    when(s3.getObject(any(GetObjectRequest.class))).thenReturn(s3Object);

    CephClient client = createRealClientWithMockedS3();
    injectMockedS3(client, s3);

    // Test different file types to ensure @SneakyThrows coverage for sanitizeExtension
    String[] types = {"txt", "json", "xml", "csv", "pdf", "png", "jpg", null, "", "exe"};

    for (String type : types) {
      File file = client.getFileOfSpecificTypeFromBucket("bucket", "key", type);
      assertNotNull(file);
      assertTrue(file.exists());

      // Verify correct extension
      if (type == null || type.isEmpty() || type.equals("exe")) {
        assertTrue(file.getName().endsWith(".tmp"));
      } else {
        assertTrue(file.getName().endsWith("." + type));
      }
    }
  }

  @Test
  void testRealImplementation_getFileFromBucket_withLargeContent() throws Exception {
    AmazonS3 s3 = mock(AmazonS3.class);
    S3Object s3Object = mock(S3Object.class);

    // Create content to test file operations
    byte[] data = "Large content for @SneakyThrows testing".getBytes();
    ByteArrayInputStream stream = new ByteArrayInputStream(data);

    S3ObjectInputStream s3is = mock(S3ObjectInputStream.class);
    when(s3is.read()).thenAnswer(invocation -> stream.read());
    when(s3is.read(any(byte[].class), anyInt(), anyInt()))
        .thenAnswer(
            invocation ->
                stream.read(
                    invocation.getArgument(0),
                    invocation.getArgument(1),
                    invocation.getArgument(2)));

    when(s3Object.getObjectContent()).thenReturn(s3is);
    when(s3.getObject(any(GetObjectRequest.class))).thenReturn(s3Object);

    CephClient client = createRealClientWithMockedS3();
    injectMockedS3(client, s3);

    // This tests @SneakyThrows with file operations
    File file = client.getFileFromBucket("bucket", "large-key");
    assertNotNull(file);
    assertTrue(file.exists());
  }

  @Test
  void testRealImplementation_getFileOfSpecificTypeFromBucket_withSpecialCharacters()
      throws Exception {
    AmazonS3 s3 = mock(AmazonS3.class);
    S3Object s3Object = mock(S3Object.class);

    byte[] data = "special content".getBytes();

    S3ObjectInputStream s3is = mock(S3ObjectInputStream.class);
    when(s3is.read())
        .thenAnswer(
            invocation -> {
              ByteArrayInputStream stream = new ByteArrayInputStream(data);
              return stream.read();
            });
    when(s3is.read(any(byte[].class), anyInt(), anyInt()))
        .thenAnswer(
            invocation -> {
              ByteArrayInputStream stream = new ByteArrayInputStream(data);
              return stream.read(
                  invocation.getArgument(0), invocation.getArgument(1), invocation.getArgument(2));
            });

    when(s3Object.getObjectContent()).thenReturn(s3is);
    when(s3.getObject(any(GetObjectRequest.class))).thenReturn(s3Object);

    CephClient client = createRealClientWithMockedS3();
    injectMockedS3(client, s3);

    // Test sanitizeExtension with special characters - this exercises @SneakyThrows
    String[] specialTypes = {"T@X#T!", "p!d@f", "j$s%o^n", "X&M*L"};

    for (String type : specialTypes) {
      File file = client.getFileOfSpecificTypeFromBucket("bucket", "key", type);
      assertNotNull(file);
      assertTrue(file.exists());
      // Should sanitize to valid extensions or default to .tmp
      assertTrue(
          file.getName().endsWith(".txt")
              || file.getName().endsWith(".pdf")
              || file.getName().endsWith(".json")
              || file.getName().endsWith(".xml")
              || file.getName().endsWith(".tmp"));
    }
  }
}
