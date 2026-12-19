package com.vidyasetu.catalog.service;

public final class CatalogExceptions {
	private CatalogExceptions() {
	}

	public static class CatalogNotFoundException extends RuntimeException {
		public CatalogNotFoundException(String message) {
			super(message);
		}
	}

	public static class CatalogConflictException extends RuntimeException {
		public CatalogConflictException(String message) {
			super(message);
		}
	}

	public static class InvalidCatalogRequestException extends RuntimeException {
		public InvalidCatalogRequestException(String message) {
			super(message);
		}
	}
}
