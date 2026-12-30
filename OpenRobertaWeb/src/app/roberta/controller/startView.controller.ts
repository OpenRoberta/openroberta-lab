/**
 * @fileOverview Provides the view/tab as a start screen.
 *               All available robots/systems are shown in a bootstrap table with card view. From this view one can select a system to load it, with or without
 *               extensions (currently only nn), if supported.
 *
 * @author Beate Jost <beate.jost@smail.inf.h-brs.de>
 */
import * as GUISTATE_C from 'guiState.controller';
import * as STARTVIEW from 'startView.model';

import { CardView } from 'table';
import * as $ from 'jquery';
import 'bootstrap-table';
// @ts-ignore
import * as Blockly from 'blockly';
import * as TOUR_C from 'tour.controller';
import * as PROGRAM_C from 'program.controller';
import * as IMPORT_C from 'import.controller';
import * as UTIL from 'util.roberta';
import * as MSG from 'message';

var robots = [];
// robot and extensions that were active when the start view was opened the last time; used to preselect them in the robot list
var previousRobot: string;
var previousExtensions: object = {};
var mainCallback: Function;
var uniqueProgLanguages: string[] = [];
const numPopularRobots: number = 8;
const maxNews: number = 3;
const NEWS_TEXTS = {
    de: { header: 'Neues aus dem Open Roberta Lab', more: 'Mehr erfahren' },
    en: { header: 'News from the Open Roberta Lab', more: 'Read more' },
    es: { header: 'Novedades del Open Roberta Lab', more: 'Más información' },
};

export function init(callback: Function) {
    mainCallback = callback;
    let ready = $.Deferred();
    let r = GUISTATE_C.getRobots();
    robots = Object.keys(r).map(function (index) {
        let robot = r[index];
        if (robot['sim']) {
            robot['extensions']['sim'] = true;
        } else {
            robot['extensions']['sim'] = false;
        }
        delete robot['sim'];
        return robot;
    });
    const iCalliopeNoBlue = robots.findIndex((robot, index) => {
        return robot.name === 'calliope2017NoBlue';
    });
    const iCalliopeBlue: number = robots.findIndex((robot, index) => {
        return robot.name === 'calliope2017';
    });
    if (iCalliopeNoBlue > -1 && iCalliopeBlue > -1) {
        robots[iCalliopeNoBlue].extensions.blue = true;
        robots.splice(iCalliopeBlue, 1);
    }
    robots.forEach(function (row, index) {
        row.rowNum = index;
    });
    let progLanguages = robots.map((robot) => robot.progLanguage);
    uniqueProgLanguages = progLanguages.filter(function (item, pos) {
        return progLanguages.indexOf(item) == pos;
    });

    const preload = (src) =>
        new Promise(function (resolve, reject) {
            const img = new Image();
            img.onload = function () {
                resolve(img);
            };
            img.onerror = function () {
                console.error('could not preload ' + src);
                resolve(null);
            };
            img.src = src;
        });

    const preloadAll = (images) => Promise.all(images.map(preload));
    let images = robots.map((robot) => '/css/img/system_preview/' + robot.name + '.jpg');
    $.when(preloadAll(images)).then((images) => {
        initRobotList();
        initRobotToolbar();
        initRobotListEvents();
        fetchRSSFeed();
        ready.resolve();
    });
    return ready.promise();
}

function initRobotToolbar() {
    let selectFeature = $('#startFeatureTemplate').html();
    let selectProgLanguage = $('#startProgrammingLanguageTemplate').html();
    let $selectFeature = $(selectFeature);
    let $selectProgLanguage = $(selectProgLanguage);
    translate($selectFeature);
    translate($selectProgLanguage);
    $('#start .fixed-table-toolbar').append($selectFeature);
    $('#start .fixed-table-toolbar .btn-group:last-child').prepend($selectProgLanguage);
}

function initRobotList() {
    const myLang = GUISTATE_C.getLanguage();
    const startRobots = robots.slice(0, numPopularRobots);
    function clickRobot(e, value, row, optBookmark?) {
        e.stopPropagation();
        $('.accordion-collapse.show').collapse('hide');
        let extensions = {};
        $(e.target)
            .closest('.card-views')
            .find('.form-check-input')
            .each(function () {
                if ($(this).prop('checked')) {
                    let extension: string = $(this).val().toString();
                    extensions[extension] = true;
                }
            });
        let robot = row.name;
        if (extensions.hasOwnProperty('blue') && extensions['blue'] && row.name === 'calliope2017NoBlue') {
            robot = 'calliope2017';
        }
        mainCallback(robot, extensions); // TODO call mainCallback(row.name, extensions)
        UTIL.cleanUri();
        if (optBookmark) {
            var uri;
            $(window).oneWrap('hashchange', function () {
                window.history.replaceState({}, document.title, uri);
            });
            const extensionsArray: string[] = Object.keys(extensions).map((key) => key);
            uri = window.location.toString();
            uri += '?loadSystem=' + robot + '&extensions=' + extensionsArray.join(',');
            window.history.replaceState({}, document.title, uri);
            $('#show-message').oneWrap('hidden.bs.modal', function (e) {
                e.preventDefault();
                UTIL.cleanUri();
            });
            // @ts-ignore
            MSG.displayMessage('POPUP_CREATE_BOOKMARK', 'POPUP', '');
        }
        return false;
    }
    function clickBookmark(e, value, row) {
        clickRobot(e, value, row, true);
    }
    const myOptions = {
        columns: [
            {
                field: 'rowNum',
                sortable: true,
                visible: false,
                searchable: false,
            },
            {
                field: 'announcement',
                title: '',
                searchable: false,
                formatter: function (announcement, row, index) {
                    let html: string =
                        '<a href="#" class="pick typcn typcn-star-outline bookmark" rel="tooltip" data-bs-placement="top" data-bs-original-title="' +
                        Blockly.Msg.START_BOOKMARK_TOOLTIP +
                        '" aria-label="' +
                        Blockly.Msg.START_BOOKMARK_TOOLTIP +
                        '"  lkey="Blockly.Msg.START_BOOKMARK_TOOLTIP" title=""></a>';
                    if (announcement && announcement === 'beta') {
                        return html + "<img class='img-beta' src='/css/img/beta.png' alt='beta' />";
                    } else if (announcement && announcement === 'deprecated') {
                        return html + "<img class='img-deprecated' src='/css/img/deprecated.png' alt='deprecated' />";
                    } else {
                        return html;
                    }
                },
                events: {
                    'click .pick': clickBookmark,
                },
            },
            {
                field: 'group',
                sortable: true,
                searchable: true,
                visible: false,
            },
            {
                field: 'name',
                title: '',
                sortable: true,
                searchable: false,
                formatter: CardView.robotImage,
                events: {
                    'click .robotImage': function (e, value, row) {
                        clickRobot(e, value, row, false);
                    },
                },
            },
            {
                field: 'progLanguage',
                visible: false,
                sortable: true,
                searchable: false,
            },
            {
                field: 'realName',
                title: '',
                sortable: true,
                searchable: true,
                searchFormatter: false,
                searchAccentNeutralise: true,
                formatter: function (realName) {
                    return '<div class="robotName">' + realName + '</div>';
                },
            },
            {
                title: '',
                field: 'extensions',
                searchable: false,
                formatter: function (extensions, row, index) {
                    let myextensions = $('#startSelectionTemplate').html();
                    let $myextensions = $(myextensions);
                    $myextensions.addClass('invisible');
                    $myextensions.find('.accordion-button.collapsed').attr({ 'aria-controls': 'extend_' + index, 'data-bs-target': '#extend_' + index });
                    $myextensions.find('.accordion-collapse.collapse').attr({ id: 'extend_' + index });
                    for (const value in extensions) {
                        // sim is currently not selectable but always available if supported
                        if (value === 'sim') {
                            continue;
                        }
                        if (extensions[value] !== 'never') {
                            $myextensions.removeClass('invisible');
                            $myextensions
                                .find('#extend_' + value)
                                .parent()
                                .removeClass('hidden');
                            if (extensions[value] === 'always') {
                                $myextensions.find('#extend_' + value).attr({ checked: 'checked', disabled: true, readOnly: true });
                            }
                            translate($myextensions);
                        }
                    }
                    return $myextensions[0].outerHTML;
                },
            },
            {
                title: '',
                field: 'startNow',
                searchable: false,
                formatter: function () {
                    return (
                        '<button href="#" lkey="Blockly.Msg.START_START" class="btn start pick typcn typcn-arrow-right" role="button">' +
                        Blockly.Msg.START_START +
                        '</button>'
                    );
                },
                events: {
                    'click .pick': function (e, value, row) {
                        clickRobot(e, value, row, false);
                    },
                },
            },
        ],
        locale: myLang,
        toolbar: '#robotListToolbar',
        cardView: 'true',
        search: true,
        rowStyle: {
            //classes: 'col-xxl-2  col-md-4 col-sm-6 col-xs-12',
            classes: 'col-xxl-3 col-sm-6 col-xs-12',
        },
        showRefresh: false,
        buttons: function () {
            return {
                popularRobots: {
                    html:
                        '<button class="nav-link active start" data-bs-toggle="button" autocomplete="off" aria-pressed="true" data-bs-original-title="" id="popularRobots" lkey="Blockly.Msg.START_POPULAR_ROBOTS">' +
                        Blockly.Msg.START_POPULAR_ROBOTS +
                        '</button>',
                },
                allRobots: {
                    html:
                        '<button class="nav-link start" data-bs-toggle="button" autocomplete="off" aria-pressed="false" data-bs-original-title="" id="allRobots" lkey="Blockly.Msg.START_ALL_ROBOTS">' +
                        Blockly.Msg.START_ALL_ROBOTS +
                        '</button><span id="results"></span>&nbsp;<span id="labelResults" lkey="Blockly.Msg.START_RESULTS">' +
                        Blockly.Msg.START_RESULTS +
                        '</span>',
                },
            };
        },
        buttonsAlign: 'left',
        filterControlContainer: true,
    };
    $('#robotTable').bootstrapTable(myOptions);
    $('#robotTable').bootstrapTable('load', startRobots);
    $('.bookmark').tooltip({ trigger: 'hover' });
    $('#start input.form-control.search-input').attr('placeholder', Blockly.Msg.START_FORMATSEARCH);
    translate($('#robotTable'));
    $('#start .fixed-table-toolbar>.float-right').toggleClass('hidden');
    $('span#results').text(startRobots.length);
}
/**
 * Check the extension checkboxes of the robot, that was active before the start view was opened (e.g. 'nn' activated by an import).
 * Extensions that are always on stay as they are, the other robots are not touched.
 */
function preselectPreviousExtensions() {
    if (!previousRobot) {
        return;
    }
    const data = $('#robotTable').bootstrapTable('getData');
    $('#robotTable tbody tr').each(function () {
        const row = data[$(this).data('index')];
        // the robot list shows calliope2017 and calliope2017NoBlue in one row
        if (row && (row.name === previousRobot || (row.name === 'calliope2017NoBlue' && previousRobot === 'calliope2017'))) {
            Object.keys(previousExtensions).forEach((extension) => {
                if (previousExtensions[extension] && row.extensions[extension] && row.extensions[extension] !== 'never') {
                    $(this)
                        .find('#extend_' + extension)
                        .prop('checked', true);
                }
            });
        }
    });
}
function initView() {
    $('.mainTab').parent().addClass('invisible');
    $('.notStart').addClass('disabled');
    $('#header').removeClass('shadow');
    if (GUISTATE_C.getRobot()) {
        previousRobot = GUISTATE_C.getRobot();
        previousExtensions = Object.assign({}, GUISTATE_C.getExtensions());
    }
    GUISTATE_C.resetRobot();
    preselectPreviousExtensions();
    GUISTATE_C.setView('tabStart');
}
function initRobotListEvents() {
    $('#tabStart').onWrap('show.bs.tab', function (e) {
        initView();
    });
    let popularRobots = function () {
        if (!$('#allRobots').hasClass('active')) {
            $(this).addClass('active');
            return false;
        }
        $('#more').toggleClass('more');
        $('#more').attr('lkey', 'Blockly.Msg.START_ALL_ROBOTS');
        $('#more').text(Blockly.Msg.START_ALL_ROBOTS);
        $('#start .fixed-table-toolbar>.float-right').toggleClass('hidden');
        $('#allRobots').toggleClass('active');
        $('#allRobots').attr('aria-pressed', 'false');
        let myRobots = robots.slice(0, numPopularRobots);
        $('#robotTable').bootstrapTable('load', myRobots);
        $('#robotTable').bootstrapTable('resetSearch', '');
        $('#robotTable').bootstrapTable('sortBy', { field: 'rowNum', sortOrder: 'asc' });
        $('#robotTable').bootstrapTable('filterBy', []);
        $('#start').animate({ scrollTop: $('.section--white').height() }, 500);
    };
    $('#popularRobots').onWrap('click', popularRobots);
    let allRobots = function () {
        if (!$('#popularRobots').hasClass('active')) {
            $(this).addClass('active');
            return false;
        }
        $('input.progLang, input.feature').each(function () {
            $(this).prop('checked', false);
        });
        $('#more').toggleClass('more');
        $('#more').attr('lkey', 'Blockly.Msg.START_POPULAR_ROBOTS');
        $('#more').text(Blockly.Msg.START_POPULAR_ROBOTS);
        $('#start .fixed-table-toolbar>.float-right').toggleClass('hidden');
        $('#popularRobots').toggleClass('active');
        $('#popularRobots').attr('aria-pressed', 'false');
        $('#robotTable').bootstrapTable('load', robots);
        $('#robotTable').bootstrapTable('filterBy', []);
        $('#robotTable').bootstrapTable('sortBy', { field: 'realName', sortOrder: 'asc' });
        $('#start').animate({ scrollTop: $('.section--white').height() }, 500);
        $('#start input.form-control.search-input').trigger('focus');
    };
    $('#allRobots').onWrap('click', allRobots);
    $('#more').onWrap('click', function () {
        var $this = $(this);
        if ($this.hasClass('more')) {
            $('#allRobots').trigger('click');
            allRobots();
        } else {
            $('#popularRobots').trigger('click');
            popularRobots();
        }
    });
    $('#robotTable').on('post-body.bs.table', function (e, data) {
        $('span#results').text(data.length);
        $('.bookmark').tooltip({ trigger: 'hover' });
        preselectPreviousExtensions();
    });
    $('#start .btn-group input').onWrap('change', function (e) {
        let myFilter: {} = {};
        const myFilterAlgorithm: {} = {
            filterAlgorithm: (row, filters) => {
                let foundExt: boolean = true;
                filters.extensions.forEach((filterExtension) => {
                    if (!row.extensions[filterExtension]) {
                        foundExt = false;
                    } else if (row.extensions[filterExtension] === 'never') {
                        foundExt = false;
                    }
                });
                let foundProgLang: boolean = false;
                filters.progLanguage.forEach((filterProgLanguage) => {
                    if (row.progLanguage === filterProgLanguage) {
                        foundProgLang = true;
                    }
                });
                return foundExt && foundProgLang;
            },
        };
        myFilter['progLanguage'] = [];
        myFilter['extensions'] = [];
        $('input.progLang').each(function () {
            if ($(this).prop('checked')) {
                myFilter['progLanguage'].push($(this).val().toString());
            }
        });
        if (myFilter['progLanguage'].length === 0) {
            myFilter['progLanguage'] = uniqueProgLanguages;
        }
        $('input.feature').each(function () {
            if ($(this).prop('checked')) {
                myFilter['extensions'].push($(this).val().toString());
            }
        });
        $('#robotTable').bootstrapTable('filterBy', myFilter, myFilterAlgorithm);
    });
    $('#startImportProg').onWrap(
        'click',
        function (e) {
            e.stopPropagation();
            IMPORT_C.importXmlFromStart(mainCallback);
        },
        'import clicked'
    );
    $('#takeATour').onWrap(
        'click',
        function (e) {
            e.stopPropagation();
            mainCallback('ev3lejosv1', {}, function () {
                PROGRAM_C.newProgram(true);
                TOUR_C.start('welcome');
            });
        },
        'take a tour clicked'
    );
}

function translate($element: JQuery<HTMLElement>): void {
    $element.find('[lkey]').each(function (index) {
        let lkey = $(this).attr('lkey');
        let key = lkey.replace('Blockly.Msg.', '');
        if ($(this).attr('rel') === 'tooltip') {
            $(this).attr('data-bs-original-title', Blockly.Msg[key]);
        } else {
            $(this).html(Blockly.Msg[key]);
        }
    });
}

function loadImages(names: string[]) {
    let imgPath: string = '/css/img/system_preview/';
    let i = 0;
    let numLoading = names.length;
    const onload = function () {
        --numLoading === 0;
    };
    const images = {};
    while (i < names.length) {
        const img = (images[names[i]] = new Image());
        img.onload = onload;
        img.onerror = function (e) {
            console.error(e);
        };
        img.src = imgPath + names[i++];
    }
    return images;
}

/**
 * Show the latest news above the footer, in English if there are no news in the language of the lab
 */
function fetchRSSFeed() {
    const language: string = GUISTATE_C.getLanguage();
    const newsLanguage: string = NEWS_TEXTS[language] ? language : 'en';
    const errorFn = function () {
        if (GUISTATE_C.getLanguage() === language) {
            $('#section--news').remove();
        }
    };
    const successFn = function (response) {
        if (GUISTATE_C.getLanguage() !== language) {
            return; // the language was switched while the news were loading
        }
        $('#section--news').remove();
        const $items = $(response).find('item').slice(0, maxNews);
        if ($items.length === 0) {
            return;
        }
        const $newsSection = $(
            '<section class="section--white" id="section--news"><div class="container-fluid"><div class="row justify-content-center"><div class="col col-12 col-xl-10 col-xxl-8 col-xxxl-6 my-4"><div class="teaser-news"></div></div></div></div></section>'
        );
        const $news = $newsSection.find('.teaser-news');
        $('<div class="teaser-news--header"></div>').text(NEWS_TEXTS[newsLanguage].header).appendTo($news);
        $items.each(function () {
            $news.append(createNewsItem($(this), NEWS_TEXTS[newsLanguage].more));
        });
        $newsSection.insertBefore('#start footer');
    };
    STARTVIEW.fetchRSS(newsLanguage, successFn, errorFn);
}

function createNewsItem($item, more: string) {
    const isWebAddress = (url: string) => /^https?:\/\//i.test(url || '');
    // the description may contain html, only its text is shown
    const description = new DOMParser().parseFromString($item.children('description').text(), 'text/html').body.textContent;
    const link = $item.children('link').text().trim();
    const image = $item.children('enclosure').attr('url');

    const $row = $('<div class="row align-items-center teaser-news--item"></div>');
    const $text = $('<div class="col-12 col-md order-2 order-md-1 teaser-news--body"></div>').appendTo($row);
    $('<h3></h3>').text($item.children('title').text()).appendTo($text);
    $('<p class="teaser"></p>').text(description).appendTo($text);
    if (isWebAddress(link)) {
        $('<a target="_blank" rel="noopener" class="teaser-news--link button button--light"></a>').attr('href', link).text(more).appendTo($text);
    }
    if (isWebAddress(image)) {
        const $image = $('<div class="col-12 col-md-5 col-lg-4 order-1 order-md-2 mb-3 mb-md-0"></div>').appendTo($row);
        $('<img class="teaser-news--image" alt="">')
            .on('error', () => $image.remove())
            .attr('src', image)
            .appendTo($image);
    }
    return $row;
}

export function switchLanguage() {
    fetchRSSFeed();
}
