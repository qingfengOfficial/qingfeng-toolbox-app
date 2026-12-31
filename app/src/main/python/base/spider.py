# -*- coding: utf-8 -*-
"""Minimal TVBox Spider base class used by cloud video source scripts."""
import threading


class Spider(object):
    def init(self, extend=""):
        pass

    def getName(self):
        return ""

    def isVideoFormat(self, url):
        return False

    def manualVideoCheck(self):
        return False

    def destroy(self):
        pass


class DummyLock(object):
    def __enter__(self):
        return self

    def __exit__(self, *args):
        return False
