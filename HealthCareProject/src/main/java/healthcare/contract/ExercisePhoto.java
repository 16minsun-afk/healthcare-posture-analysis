package healthcare.contract;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * 분석사진: 앱 내부에서 다루는 운동 사진의 참조와 형식.
 *
 * <p>영속 DB 엔티티가 아니며, 원본 사진을 복사·저장하지 않고 로컬 참조만 보관한다.</p>
 */
public final class ExercisePhoto {

    private static final Set<String> SUPPORTED_MEDIA_TYPES = Set.of("image/jpeg", "image/png", "image/bmp");

    private final Path localRef;
    private final String mediaType;
    private final PhotoSource source;

    /**
     * 분석사진을 생성한다.
     *
     * @param localRef  로컬 사진 참조(파일 경로)
     * @param mediaType 미디어 형식(예: image/png)
     * @param source    사진 출처
     */
    public ExercisePhoto(Path localRef, String mediaType, PhotoSource source) {
        this.localRef = Objects.requireNonNull(localRef, "localRef");
        this.mediaType = Objects.requireNonNull(mediaType, "mediaType");
        this.source = Objects.requireNonNull(source, "source");
    }

    /**
     * 파일 확장자로 미디어 형식을 추정하여 분석사진을 만든다.
     *
     * @param path   사진 파일 경로
     * @param source 사진 출처
     * @return 분석사진
     */
    public static ExercisePhoto of(Path path, PhotoSource source) {
        return new ExercisePhoto(path, mediaTypeOf(path), source);
    }

    private static String mediaTypeOf(Path path) {
        String name = path.getFileName() == null ? "" : path.getFileName().toString().toLowerCase(Locale.ROOT);
        if (name.endsWith(".jpg") || name.endsWith(".jpeg")) {
            return "image/jpeg";
        }
        if (name.endsWith(".png")) {
            return "image/png";
        }
        if (name.endsWith(".bmp")) {
            return "image/bmp";
        }
        return "application/octet-stream";
    }

    /**
     * 사진 파일을 읽을 수 있는지 확인한다.
     *
     * @return 일반 파일이고 읽기 가능하면 true
     */
    public boolean isReadable() {
        return Files.isRegularFile(localRef) && Files.isReadable(localRef);
    }

    /**
     * 분석이 지원하는 형식(JPEG, PNG, BMP)인지 확인한다.
     *
     * @return 지원 형식이면 true
     */
    public boolean isSupported() {
        return SUPPORTED_MEDIA_TYPES.contains(mediaType);
    }

    /**
     * 로컬 사진 참조를 돌려준다.
     *
     * @return 파일 경로
     */
    public Path getLocalRef() {
        return localRef;
    }

    /**
     * 미디어 형식을 돌려준다.
     *
     * @return 미디어 형식 문자열
     */
    public String getMediaType() {
        return mediaType;
    }

    /**
     * 사진 출처를 돌려준다.
     *
     * @return 촬영 또는 갤러리
     */
    public PhotoSource getSource() {
        return source;
    }
}
