import * as $ from 'jquery';

/**
 * RSS news feeds of the Roberta website, one per language. No news are shown as long as the address of a feed is empty.
 */
const NEWS_FEEDS = {
    de: '',
    en: '',
    es: '',
};

/**
 * Fetch the news feed for the given language
 */
export function fetchRSS(language: string, successFn, errorFn) {
    const url = NEWS_FEEDS[language];
    if (!url) {
        return errorFn();
    }
    $.ajax({
        url: url,
        dataType: 'xml',
        error: errorFn,
        success: successFn,
    });
}
