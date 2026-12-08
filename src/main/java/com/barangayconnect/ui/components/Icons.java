package com.barangayconnect.ui.components;

import javax.swing.Icon;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;

/**
 * Simple line icons drawn with Java2D, so the application needs no image files
 * or icon libraries and the icons stay sharp at any screen scaling.
 *
 * <p>Each icon is drawn on an imaginary 24 x 24 grid and scaled to the requested size.</p>
 */
public final class Icons {

    /** The available icon shapes. */
    public enum Type {
        DASHBOARD, RESIDENTS, COMPLAINTS, REQUESTS, REPORTS, AUDIT, DSA, PROFILE, LOGOUT, KEY, HOME,
        CALENDAR, EMERGENCY, ANNOUNCEMENT, EVENT, SEARCH, FEEDBACK, LIST, BELL, SETTINGS, FOLDER, LOCK, CAMERA,
        MENU, CHEVRON_DOWN, CHEVRON_LEFT, CHEVRON_RIGHT, CHECK, CLOSE, INFO, PLUS, EYE, DOWNLOAD, PRINT, EDIT, TRASH,
        REFRESH, FILTER, INBOX, CLOCK, MAP_PIN, PHONE, CHECK_CIRCLE, ALERT_CIRCLE, SEND, SHIELD, MAIL, TAG, USER_PLUS,
        PACKAGE, CHART_PIE, HELP,
        // Navigation icons (Lucide-inspired outlines): folder-open, activity, calendar-check,
        // user-round, briefcase, sliders-horizontal, contact (ID card) and message-square.
        FOLDER_OPEN, ACTIVITY, CALENDAR_CHECK, USER_ROUND, BRIEFCASE, SLIDERS, ID_CARD, MESSAGE_SQUARE,
        // Appearance (theme) icons: sun = Light, moon = Dark, monitor = System default.
        SUN, MOON, MONITOR
    }

    private Icons() {
    }

    /**
     * @param type  which icon to draw
     * @param size  width and height in pixels
     * @param color line color
     * @return a Swing icon
     */
    public static Icon get(Type type, int size, Color color) {
        return new Icon() {
            @Override
            public void paintIcon(Component c, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.translate(x, y);
                g2.scale(size / 24.0, size / 24.0);
                g2.setColor(color);
                g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                draw(type, g2);
                g2.dispose();
            }

            @Override
            public int getIconWidth() {
                return size;
            }

            @Override
            public int getIconHeight() {
                return size;
            }
        };
    }

    /**
     * The icon centered in a softly tinted circle (icon chips on cards, empty states and dialogs).
     *
     * @param diameter circle size in pixels
     */
    public static Icon chip(Type type, int diameter, Color color) {
        return chip(type, diameter, color, Theme.tint(color, 0.12));
    }

    public static Icon chip(Type type, int diameter, Color color, Color background) {
        int iconSize = Math.round(diameter * 0.5f);
        Icon inner = get(type, iconSize, color);
        return new Icon() {
            @Override
            public void paintIcon(Component c, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(background);
                g2.fillRoundRect(x, y, diameter, diameter, diameter * 2 / 3, diameter * 2 / 3);
                g2.dispose();
                inner.paintIcon(c, g, x + (diameter - iconSize) / 2, y + (diameter - iconSize) / 2);
            }

            @Override
            public int getIconWidth() {
                return diameter;
            }

            @Override
            public int getIconHeight() {
                return diameter;
            }
        };
    }

    private static void draw(Type type, Graphics2D g) {
        switch (type) {
            case DASHBOARD -> {
                g.draw(new RoundRectangle2D.Double(3, 3, 7.5, 7.5, 2, 2));
                g.draw(new RoundRectangle2D.Double(13.5, 3, 7.5, 7.5, 2, 2));
                g.draw(new RoundRectangle2D.Double(3, 13.5, 7.5, 7.5, 2, 2));
                g.draw(new RoundRectangle2D.Double(13.5, 13.5, 7.5, 7.5, 2, 2));
            }
            case RESIDENTS -> {
                g.draw(new Ellipse2D.Double(5, 4, 7, 7));
                g.draw(arc(2, 21, 15, 7));
                g.draw(new Ellipse2D.Double(14, 5, 5, 5));
                g.draw(new Line2D.Double(17, 13.5, 20, 14.5));
                g.draw(new Line2D.Double(20, 14.5, 22, 20));
            }
            case PROFILE -> {
                g.draw(new Ellipse2D.Double(8, 3.5, 8, 8));
                g.draw(arc(4, 21, 16, 7));
            }
            case COMPLAINTS -> {
                Path2D bubble = new Path2D.Double();
                bubble.moveTo(4, 5);
                bubble.lineTo(20, 5);
                bubble.lineTo(20, 16);
                bubble.lineTo(11, 16);
                bubble.lineTo(6, 20);
                bubble.lineTo(6, 16);
                bubble.lineTo(4, 16);
                bubble.closePath();
                g.draw(bubble);
                g.draw(new Line2D.Double(12, 8, 12, 11.5));
                g.fill(new Ellipse2D.Double(11.1, 13, 1.8, 1.8));
            }
            case REQUESTS -> {
                Path2D page = new Path2D.Double();
                page.moveTo(6, 3);
                page.lineTo(14, 3);
                page.lineTo(19, 8);
                page.lineTo(19, 21);
                page.lineTo(6, 21);
                page.closePath();
                g.draw(page);
                g.draw(new Line2D.Double(14, 3, 14, 8));
                g.draw(new Line2D.Double(14, 8, 19, 8));
                g.draw(new Line2D.Double(9, 12, 16, 12));
                g.draw(new Line2D.Double(9, 16, 16, 16));
            }
            case REPORTS -> {
                g.draw(new Line2D.Double(3, 21, 21, 21));
                g.draw(new RoundRectangle2D.Double(5, 12, 3.5, 9, 1, 1));
                g.draw(new RoundRectangle2D.Double(10.5, 6, 3.5, 15, 1, 1));
                g.draw(new RoundRectangle2D.Double(16, 9, 3.5, 12, 1, 1));
            }
            case AUDIT -> {
                g.draw(new Ellipse2D.Double(3, 3, 18, 18));
                g.draw(new Line2D.Double(12, 7, 12, 12));
                g.draw(new Line2D.Double(12, 12, 16, 14));
            }
            case DSA -> {
                g.draw(new Ellipse2D.Double(9, 2.5, 6, 6));
                g.draw(new Ellipse2D.Double(3, 15.5, 6, 6));
                g.draw(new Ellipse2D.Double(15, 15.5, 6, 6));
                g.draw(new Line2D.Double(10.5, 8, 7.5, 15.5));
                g.draw(new Line2D.Double(13.5, 8, 16.5, 15.5));
            }
            case LOGOUT -> {
                Path2D door = new Path2D.Double();
                door.moveTo(10, 4);
                door.lineTo(4, 4);
                door.lineTo(4, 20);
                door.lineTo(10, 20);
                g.draw(door);
                g.draw(new Line2D.Double(9, 12, 20, 12));
                g.draw(new Line2D.Double(16, 8, 20, 12));
                g.draw(new Line2D.Double(16, 16, 20, 12));
            }
            case KEY -> {
                g.draw(new Ellipse2D.Double(3, 9, 7, 7));
                g.draw(new Line2D.Double(10, 12.5, 21, 12.5));
                g.draw(new Line2D.Double(17, 12.5, 17, 16));
                g.draw(new Line2D.Double(20, 12.5, 20, 15));
            }
            case HOME -> {
                Path2D house = new Path2D.Double();
                house.moveTo(3, 11);
                house.lineTo(12, 3.5);
                house.lineTo(21, 11);
                g.draw(house);
                Path2D body = new Path2D.Double();
                body.moveTo(5.5, 9.5);
                body.lineTo(5.5, 20.5);
                body.lineTo(18.5, 20.5);
                body.lineTo(18.5, 9.5);
                g.draw(body);
                g.draw(new RoundRectangle2D.Double(10, 14, 4, 6.5, 1, 1));
            }
            case CALENDAR -> {
                g.draw(new RoundRectangle2D.Double(3.5, 5, 17, 15.5, 2.5, 2.5));
                g.draw(new Line2D.Double(3.5, 10, 20.5, 10));
                g.draw(new Line2D.Double(8, 3, 8, 7));
                g.draw(new Line2D.Double(16, 3, 16, 7));
                g.fill(new Ellipse2D.Double(7, 13, 2.2, 2.2));
                g.fill(new Ellipse2D.Double(11, 13, 2.2, 2.2));
                g.fill(new Ellipse2D.Double(15, 13, 2.2, 2.2));
            }
            case EMERGENCY -> {
                Path2D triangle = new Path2D.Double();
                triangle.moveTo(12, 3.5);
                triangle.lineTo(21.5, 20);
                triangle.lineTo(2.5, 20);
                triangle.closePath();
                g.draw(triangle);
                g.draw(new Line2D.Double(12, 9.5, 12, 14));
                g.fill(new Ellipse2D.Double(11.1, 16, 1.8, 1.8));
            }
            case ANNOUNCEMENT -> {
                Path2D horn = new Path2D.Double();
                horn.moveTo(4, 9.5);
                horn.lineTo(9, 9.5);
                horn.lineTo(18, 4.5);
                horn.lineTo(18, 19.5);
                horn.lineTo(9, 14.5);
                horn.lineTo(4, 14.5);
                horn.closePath();
                g.draw(horn);
                g.draw(new Line2D.Double(7, 14.5, 8.5, 20));
                g.draw(new Line2D.Double(20.5, 10, 20.5, 14));
            }
            case EVENT -> {
                Path2D star = new Path2D.Double();
                for (int i = 0; i < 10; i++) {
                    double angle = Math.PI / 2 + i * Math.PI / 5;
                    double r = i % 2 == 0 ? 9 : 4;
                    double px = 12 + r * Math.cos(angle);
                    double py = 12.5 - r * Math.sin(angle);
                    if (i == 0) {
                        star.moveTo(px, py);
                    } else {
                        star.lineTo(px, py);
                    }
                }
                star.closePath();
                g.draw(star);
            }
            case SEARCH -> {
                g.draw(new Ellipse2D.Double(4, 4, 11.5, 11.5));
                g.draw(new Line2D.Double(14, 14, 20, 20));
            }
            case FEEDBACK -> {
                g.draw(new RoundRectangle2D.Double(3, 4, 18, 12.5, 4, 4));
                g.draw(new Line2D.Double(8, 16.5, 7, 21));
                g.draw(new Line2D.Double(7, 21, 12, 16.5));
                g.fill(new Ellipse2D.Double(7.2, 9.2, 2, 2));
                g.fill(new Ellipse2D.Double(11, 9.2, 2, 2));
                g.fill(new Ellipse2D.Double(14.8, 9.2, 2, 2));
            }
            case LIST -> {
                for (int i = 0; i < 3; i++) {
                    double y = 6 + i * 6;
                    g.fill(new Ellipse2D.Double(3.5, y - 1, 2.2, 2.2));
                    g.draw(new Line2D.Double(8.5, y, 20.5, y));
                }
            }
            case BELL -> {
                Path2D bell = new Path2D.Double();
                bell.moveTo(5, 17);
                bell.curveTo(7, 15, 6.5, 12, 6.5, 10);
                bell.curveTo(6.5, 6, 9, 4, 12, 4);
                bell.curveTo(15, 4, 17.5, 6, 17.5, 10);
                bell.curveTo(17.5, 12, 17, 15, 19, 17);
                bell.closePath();
                g.draw(bell);
                g.draw(arc(10, 18.5, 4, -3));
            }
            case SETTINGS -> {
                g.draw(new Ellipse2D.Double(8.5, 8.5, 7, 7));
                for (int i = 0; i < 8; i++) {
                    double angle = i * Math.PI / 4;
                    g.draw(new Line2D.Double(12 + 6 * Math.cos(angle), 12 + 6 * Math.sin(angle),
                            12 + 9 * Math.cos(angle), 12 + 9 * Math.sin(angle)));
                }
            }
            case FOLDER -> {
                Path2D folder = new Path2D.Double();
                folder.moveTo(3, 6);
                folder.lineTo(9.5, 6);
                folder.lineTo(11.5, 8.5);
                folder.lineTo(21, 8.5);
                folder.lineTo(21, 19.5);
                folder.lineTo(3, 19.5);
                folder.closePath();
                g.draw(folder);
            }
            case LOCK -> {
                g.draw(new RoundRectangle2D.Double(5, 10.5, 14, 10, 2, 2));
                g.draw(arc(8, 10.5, 8, 12));
                g.fill(new Ellipse2D.Double(11, 14, 2, 2));
            }
            case CAMERA -> {
                g.draw(new RoundRectangle2D.Double(3, 7, 18, 13, 3, 3));
                g.draw(new Ellipse2D.Double(8.5, 9.5, 7, 7));
                g.draw(new Line2D.Double(8, 7, 10, 4.5));
                g.draw(new Line2D.Double(10, 4.5, 14, 4.5));
                g.draw(new Line2D.Double(14, 4.5, 16, 7));
            }
            case MENU -> {
                g.draw(new Line2D.Double(4, 7, 20, 7));
                g.draw(new Line2D.Double(4, 12, 20, 12));
                g.draw(new Line2D.Double(4, 17, 20, 17));
            }
            case CHEVRON_DOWN -> g.draw(polyline(6, 9.5, 12, 15.5, 18, 9.5));
            case CHEVRON_LEFT -> g.draw(polyline(14.5, 6, 8.5, 12, 14.5, 18));
            case CHEVRON_RIGHT -> g.draw(polyline(9.5, 6, 15.5, 12, 9.5, 18));
            case CHECK -> g.draw(polyline(5, 12.5, 10, 17.5, 19.5, 7));
            case CLOSE -> {
                g.draw(new Line2D.Double(6.5, 6.5, 17.5, 17.5));
                g.draw(new Line2D.Double(17.5, 6.5, 6.5, 17.5));
            }
            case INFO -> {
                g.draw(new Ellipse2D.Double(3, 3, 18, 18));
                g.draw(new Line2D.Double(12, 11, 12, 16.5));
                g.fill(new Ellipse2D.Double(11.1, 7, 1.8, 1.8));
            }
            case HELP -> {
                g.draw(new Ellipse2D.Double(3, 3, 18, 18));
                Path2D q = new Path2D.Double();
                q.moveTo(9.5, 9.5);
                q.curveTo(9.5, 6, 14.5, 6, 14.5, 9.5);
                q.curveTo(14.5, 11.5, 12, 11.8, 12, 13.8);
                g.draw(q);
                g.fill(new Ellipse2D.Double(11.1, 16, 1.8, 1.8));
            }
            case ALERT_CIRCLE -> {
                g.draw(new Ellipse2D.Double(3, 3, 18, 18));
                g.draw(new Line2D.Double(12, 7.5, 12, 13));
                g.fill(new Ellipse2D.Double(11.1, 15.3, 1.8, 1.8));
            }
            case CHECK_CIRCLE -> {
                g.draw(new Ellipse2D.Double(3, 3, 18, 18));
                g.draw(polyline(8, 12.2, 11, 15.2, 16.5, 9.2));
            }
            case PLUS -> {
                g.draw(new Line2D.Double(12, 5, 12, 19));
                g.draw(new Line2D.Double(5, 12, 19, 12));
            }
            case EYE -> {
                Path2D eye = new Path2D.Double();
                eye.moveTo(2.5, 12);
                eye.curveTo(6, 5.5, 18, 5.5, 21.5, 12);
                eye.curveTo(18, 18.5, 6, 18.5, 2.5, 12);
                g.draw(eye);
                g.draw(new Ellipse2D.Double(9, 9, 6, 6));
            }
            case DOWNLOAD -> {
                g.draw(new Line2D.Double(12, 3.5, 12, 15));
                g.draw(polyline(7.5, 10.5, 12, 15, 16.5, 10.5));
                g.draw(polyline(4, 15.5, 4, 20, 20, 20, 20, 15.5));
            }
            case PRINT -> {
                g.draw(polyline(7, 9, 7, 3.5, 17, 3.5, 17, 9));
                g.draw(new RoundRectangle2D.Double(3.5, 9, 17, 8, 2, 2));
                g.draw(new RoundRectangle2D.Double(7, 14, 10, 6.5, 1, 1));
            }
            case EDIT -> {
                Path2D pen = new Path2D.Double();
                pen.moveTo(15.5, 4.5);
                pen.lineTo(19.5, 8.5);
                pen.lineTo(9, 19);
                pen.lineTo(4.5, 19.5);
                pen.lineTo(5, 15);
                pen.closePath();
                g.draw(pen);
                g.draw(new Line2D.Double(13, 7, 17, 11));
            }
            case TRASH -> {
                g.draw(new Line2D.Double(4, 6.5, 20, 6.5));
                g.draw(polyline(9, 6.5, 9, 4, 15, 4, 15, 6.5));
                g.draw(polyline(6, 6.5, 7, 20.5, 17, 20.5, 18, 6.5));
                g.draw(new Line2D.Double(10.2, 10.5, 10.5, 16.5));
                g.draw(new Line2D.Double(13.8, 10.5, 13.5, 16.5));
            }
            case REFRESH -> {
                Path2D arcPath = new Path2D.Double();
                arcPath.append(new java.awt.geom.Arc2D.Double(4, 4, 16, 16, 30, 280, java.awt.geom.Arc2D.OPEN), false);
                g.draw(arcPath);
                g.draw(polyline(19.5, 3.5, 19.2, 8.2, 14.5, 7.8));
            }
            case FILTER -> {
                Path2D funnel = new Path2D.Double();
                funnel.moveTo(3.5, 5);
                funnel.lineTo(20.5, 5);
                funnel.lineTo(14, 12.5);
                funnel.lineTo(14, 19);
                funnel.lineTo(10, 20.5);
                funnel.lineTo(10, 12.5);
                funnel.closePath();
                g.draw(funnel);
            }
            case INBOX -> {
                Path2D tray = new Path2D.Double();
                tray.moveTo(3, 13);
                tray.lineTo(6.5, 5);
                tray.lineTo(17.5, 5);
                tray.lineTo(21, 13);
                tray.lineTo(21, 19.5);
                tray.lineTo(3, 19.5);
                tray.closePath();
                g.draw(tray);
                g.draw(polyline(3, 13, 8.5, 13, 10, 15.5, 14, 15.5, 15.5, 13, 21, 13));
            }
            case CLOCK -> {
                g.draw(new Ellipse2D.Double(3, 3, 18, 18));
                g.draw(polyline(12, 7, 12, 12, 15.5, 14));
            }
            case MAP_PIN -> {
                Path2D pin = new Path2D.Double();
                pin.moveTo(12, 21);
                pin.curveTo(7, 15.5, 5, 12.5, 5, 9.5);
                pin.curveTo(5, 5.5, 8.2, 3, 12, 3);
                pin.curveTo(15.8, 3, 19, 5.5, 19, 9.5);
                pin.curveTo(19, 12.5, 17, 15.5, 12, 21);
                g.draw(pin);
                g.draw(new Ellipse2D.Double(9.5, 7, 5, 5));
            }
            case PHONE -> {
                Path2D phone = new Path2D.Double();
                phone.moveTo(5, 4);
                phone.lineTo(9, 4);
                phone.lineTo(10.5, 8.5);
                phone.lineTo(8.5, 10);
                phone.curveTo(9.5, 12, 12, 14.5, 14, 15.5);
                phone.lineTo(15.5, 13.5);
                phone.lineTo(20, 15);
                phone.lineTo(20, 19);
                phone.curveTo(12, 20, 4, 12, 5, 4);
                phone.closePath();
                g.draw(phone);
            }
            case SEND -> {
                Path2D plane = new Path2D.Double();
                plane.moveTo(3.5, 11);
                plane.lineTo(20.5, 3.5);
                plane.lineTo(14, 20.5);
                plane.lineTo(11, 13);
                plane.closePath();
                g.draw(plane);
                g.draw(new Line2D.Double(11, 13, 20.5, 3.5));
            }
            case SHIELD -> {
                Path2D shield = new Path2D.Double();
                shield.moveTo(12, 3);
                shield.lineTo(19.5, 6);
                shield.curveTo(19.5, 13, 16.5, 18, 12, 21);
                shield.curveTo(7.5, 18, 4.5, 13, 4.5, 6);
                shield.closePath();
                g.draw(shield);
                g.draw(polyline(9, 12, 11, 14, 15, 9.5));
            }
            case MAIL -> {
                g.draw(new RoundRectangle2D.Double(3, 5, 18, 14, 2.5, 2.5));
                g.draw(polyline(3.5, 6, 12, 13, 20.5, 6));
            }
            case TAG -> {
                Path2D tag = new Path2D.Double();
                tag.moveTo(3.5, 3.5);
                tag.lineTo(11, 3.5);
                tag.lineTo(20.5, 13);
                tag.lineTo(13, 20.5);
                tag.lineTo(3.5, 11);
                tag.closePath();
                g.draw(tag);
                g.fill(new Ellipse2D.Double(6.6, 6.6, 2.4, 2.4));
            }
            case USER_PLUS -> {
                g.draw(new Ellipse2D.Double(5, 3.5, 8, 8));
                g.draw(arc(2, 21, 14, 7));
                g.draw(new Line2D.Double(19, 8, 19, 14));
                g.draw(new Line2D.Double(16, 11, 22, 11));
            }
            case PACKAGE -> {
                Path2D box = new Path2D.Double();
                box.moveTo(12, 3);
                box.lineTo(20.5, 7.5);
                box.lineTo(20.5, 16.5);
                box.lineTo(12, 21);
                box.lineTo(3.5, 16.5);
                box.lineTo(3.5, 7.5);
                box.closePath();
                g.draw(box);
                g.draw(polyline(3.5, 7.5, 12, 12, 20.5, 7.5));
                g.draw(new Line2D.Double(12, 12, 12, 21));
            }
            case CHART_PIE -> {
                g.draw(new java.awt.geom.Arc2D.Double(3, 4, 16, 16, 90, 270, java.awt.geom.Arc2D.PIE));
                g.draw(new java.awt.geom.Arc2D.Double(6, 2, 16, 16, 0, 90, java.awt.geom.Arc2D.PIE));
            }
            case FOLDER_OPEN -> {
                Path2D back = new Path2D.Double();
                back.moveTo(3, 18.5);
                back.lineTo(3, 5.5);
                back.lineTo(9, 5.5);
                back.lineTo(11, 8);
                back.lineTo(18, 8);
                back.lineTo(18, 11);
                g.draw(back);
                Path2D front = new Path2D.Double();
                front.moveTo(3, 18.5);
                front.lineTo(6.5, 11);
                front.lineTo(21.5, 11);
                front.lineTo(18, 18.5);
                front.closePath();
                g.draw(front);
            }
            case ACTIVITY -> g.draw(polyline(2.5, 12, 6.5, 12, 9.5, 4.5, 14.5, 19.5, 17.5, 12, 21.5, 12));
            case SUN -> {
                g.draw(new Ellipse2D.Double(8, 8, 8, 8));
                for (int i = 0; i < 8; i++) {
                    double angle = i * Math.PI / 4;
                    g.draw(new Line2D.Double(12 + 7 * Math.cos(angle), 12 + 7 * Math.sin(angle),
                            12 + 9.5 * Math.cos(angle), 12 + 9.5 * Math.sin(angle)));
                }
            }
            case MOON -> {
                Path2D moon = new Path2D.Double();
                moon.moveTo(20, 14.5);
                moon.curveTo(18.8, 15.2, 17.4, 15.6, 15.9, 15.6);
                moon.curveTo(11.4, 15.6, 8.1, 12.3, 8.1, 7.8);
                moon.curveTo(8.1, 6.3, 8.5, 4.9, 9.2, 3.7);
                moon.curveTo(5.6, 4.9, 3.5, 8.2, 3.5, 11.9);
                moon.curveTo(3.5, 16.7, 7.4, 20.5, 12.2, 20.5);
                moon.curveTo(15.8, 20.5, 18.9, 18.1, 20, 14.5);
                moon.closePath();
                g.draw(moon);
            }
            case MONITOR -> {
                g.draw(new RoundRectangle2D.Double(3, 4, 18, 12.5, 3, 3));
                g.draw(new Line2D.Double(12, 16.5, 12, 20));
                g.draw(new Line2D.Double(8, 20.5, 16, 20.5));
            }
            case CALENDAR_CHECK -> {
                g.draw(new RoundRectangle2D.Double(3.5, 5, 17, 15.5, 2.5, 2.5));
                g.draw(new Line2D.Double(3.5, 10, 20.5, 10));
                g.draw(new Line2D.Double(8, 3, 8, 7));
                g.draw(new Line2D.Double(16, 3, 16, 7));
                g.draw(polyline(8.8, 15, 11, 17.2, 15.4, 12.8));
            }
            case USER_ROUND -> {
                g.draw(new Ellipse2D.Double(3, 3, 18, 18));
                g.draw(new Ellipse2D.Double(9, 7, 6, 6));
                Path2D shoulders = new Path2D.Double();
                shoulders.moveTo(6.6, 18.4);
                shoulders.curveTo(7.8, 15.5, 16.2, 15.5, 17.4, 18.4);
                g.draw(shoulders);
            }
            case BRIEFCASE -> {
                g.draw(new RoundRectangle2D.Double(3, 7.5, 18, 12.5, 2.5, 2.5));
                g.draw(polyline(9, 7.5, 9, 5, 15, 5, 15, 7.5));
                g.draw(new Line2D.Double(3, 13, 21, 13));
            }
            case SLIDERS -> {
                g.draw(new Line2D.Double(3.5, 6, 12.5, 6));
                g.draw(new Line2D.Double(17.5, 6, 20.5, 6));
                g.draw(new Ellipse2D.Double(12.5, 3.5, 5, 5));
                g.draw(new Line2D.Double(3.5, 12, 6, 12));
                g.draw(new Line2D.Double(11, 12, 20.5, 12));
                g.draw(new Ellipse2D.Double(6, 9.5, 5, 5));
                g.draw(new Line2D.Double(3.5, 18, 11.5, 18));
                g.draw(new Line2D.Double(16.5, 18, 20.5, 18));
                g.draw(new Ellipse2D.Double(11.5, 15.5, 5, 5));
            }
            case ID_CARD -> {
                g.draw(new RoundRectangle2D.Double(2.5, 5, 19, 14, 2.5, 2.5));
                g.draw(new Ellipse2D.Double(6.2, 8.2, 4.6, 4.6));
                Path2D shoulders = new Path2D.Double();
                shoulders.moveTo(5.2, 16.2);
                shoulders.curveTo(6, 13.8, 11, 13.8, 11.8, 16.2);
                g.draw(shoulders);
                g.draw(new Line2D.Double(14.5, 10, 18.5, 10));
                g.draw(new Line2D.Double(14.5, 14, 18.5, 14));
            }
            case MESSAGE_SQUARE -> {
                Path2D bubble = new Path2D.Double();
                bubble.moveTo(5.5, 4);
                bubble.lineTo(18.5, 4);
                bubble.quadTo(20.5, 4, 20.5, 6);
                bubble.lineTo(20.5, 14.5);
                bubble.quadTo(20.5, 16.5, 18.5, 16.5);
                bubble.lineTo(8.5, 16.5);
                bubble.lineTo(4, 20.5);
                bubble.lineTo(4, 6);
                bubble.quadTo(4, 4, 5.5, 4);
                bubble.closePath();
                g.draw(bubble);
            }
            default -> throw new IllegalArgumentException("Unknown icon " + type);
        }
    }

    /** An open line through the given x/y pairs. */
    private static Path2D polyline(double... points) {
        Path2D path = new Path2D.Double();
        path.moveTo(points[0], points[1]);
        for (int i = 2; i < points.length; i += 2) {
            path.lineTo(points[i], points[i + 1]);
        }
        return path;
    }

    /** Upper half of an ellipse: the "shoulders" part of a person icon. */
    private static Path2D arc(double x, double bottom, double width, double height) {
        Path2D path = new Path2D.Double();
        path.moveTo(x, bottom);
        path.curveTo(x, bottom - height, x + width, bottom - height, x + width, bottom);
        return path;
    }
}
