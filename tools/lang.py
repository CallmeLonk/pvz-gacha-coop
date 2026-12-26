"""Ngon ngu dang dung: bien moi truong PVZ_LANG = vi (mac dinh) hoac en"""
import os
LANG=os.environ.get('PVZ_LANG','vi'); assert LANG in('vi','en'),LANG
EN=LANG=='en'
TR='tr_en' if EN else 'tr'       # chu dich
NEW='new_en' if EN else 'new'    # anh ve lai
APK='out/en.apk' if EN else 'out/vh.apk'
NAME='PVZ Gacha' if EN else 'PVZ Rút Thẻ'
