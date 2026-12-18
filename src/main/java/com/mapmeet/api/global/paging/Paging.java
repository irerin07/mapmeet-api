package com.mapmeet.api.global.paging;

/**
 * 페이징 규칙. 목록 API는 Spring Data의 Pageable을 받지 않고 page·size를 int로 받는다.
 *
 * <pre>
 * public List&lt;XResponse&gt; list(
 * 		&#64;RequestParam(defaultValue = Paging.DEFAULT_PAGE) &#64;Min(value = Paging.FIRST_PAGE, message = Paging.PAGE_MESSAGE) int page,
 * 		&#64;RequestParam(defaultValue = Paging.DEFAULT_SIZE) &#64;Min(value = 1, message = Paging.SIZE_MESSAGE)
 * 		&#64;Max(value = Paging.MAX_SIZE, message = Paging.SIZE_MESSAGE) int size)
 * </pre>
 *
 * 서비스·리포지토리도 page·size를 int 그대로 넘기고, 쿼리에서 {@link #offset(int, int)}와 size로 자른다.
 */
public final class Paging {

	/** 첫 페이지 번호. 화면에 보이는 번호와 같게 1부터 센다 */
	public static final int FIRST_PAGE = 1;

	/** 한 번에 받을 수 있는 최대 개수 */
	public static final int MAX_SIZE = 100;

	/** page를 보내지 않았을 때 (애너테이션 값이라 문자열) */
	public static final String DEFAULT_PAGE = "1";

	/** size를 보내지 않았을 때 (애너테이션 값이라 문자열) */
	public static final String DEFAULT_SIZE = "20";

	public static final String PAGE_MESSAGE = "page는 1 이상이어야 합니다.";

	public static final String SIZE_MESSAGE = "size는 1부터 100 사이여야 합니다.";

	private Paging() {
	}

	/** 건너뛸 개수. page는 1부터 세므로 앞 페이지 수(page - 1)에 size를 곱한다 */
	public static long offset(int page, int size) {
		return (long) (page - FIRST_PAGE) * size;
	}

	/** 다음 페이지가 있는지 알기 위해 쿼리에서 가져올 개수 (size + 1). 결과는 PagedResult.fromFetched로 넘긴다 */
	public static int fetchSize(int size) {
		return size + 1;
	}

}
